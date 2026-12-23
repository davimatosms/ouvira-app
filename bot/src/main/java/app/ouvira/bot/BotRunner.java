package app.ouvira.bot;

import app.ouvira.bot.SessionMachine.Outcome;
import app.ouvira.bot.SessionMachine.Phase;
import app.ouvira.bot.SessionMachine.Signal;
import app.ouvira.bot.SessionMachine.Step;
import app.ouvira.bot.platform.GoogleMeetBot;
import app.ouvira.bot.platform.MeetingBot;
import app.ouvira.bot.platform.Participants;
import app.ouvira.bot.platform.TeamsBot;
import app.ouvira.bot.platform.ZoomBot;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Roda uma sessão do início ao fim: abre o Chromium, entra na reunião, espera a admissão, avisa no chat, grava,
 * vigia o chat e a chamada e, ao terminar, sobe o áudio (ou descarta, ou pede à API para apagar tudo no opt-out).
 * As decisões ficam na {@link SessionMachine}; aqui só há ligação com o navegador, o ffmpeg e a API.
 */
public class BotRunner {

    private static final Logger log = LoggerFactory.getLogger(BotRunner.class);
    private static final Set<String> REPORTABLE = Set.of("ENTRANDO", "SALA_DE_ESPERA", "GRAVANDO", "NAO_ADMITIDO", "REMOVIDO", "ERRO");
    private static final Duration LOOP = Duration.ofSeconds(2);
    static final Duration SPEAKERS_EVERY = Duration.ofSeconds(5);
    /** De quanto em quanto tempo o robô confere, ao vivo, se o som da chamada chega ao gravador (#465). */
    static final Duration SOUND_EVERY = Duration.ofSeconds(90);
    /**
     * O Meet mostrou alguém (que não o robô) falando nesse intervalo: há gente na chamada, mesmo que o painel de
     * pessoas conte zero ou não dê para ler. Evita o robô sair de uma reunião viva porque o painel mudou.
     */
    static final Duration SPEAKING_MEANS_PRESENT = Duration.ofSeconds(20);
    static final int SOUND_PROBE_SECONDS = 3;
    static final Duration SPEAKERS_SILENT = Duration.ofMinutes(3);
    private static final Duration HEARTBEAT = Duration.ofSeconds(20);
    /** Sozinho na chamada por este tempo: o robô sai (alguém pode ter caído e voltado). */
    static final Duration ALONE_GRACE = Duration.ofSeconds(30);
    /** Esperas antes da 2ª e da 3ª tentativa de enviar o áudio (a API pode estar reiniciando num deploy). */
    static final List<Duration> UPLOAD_RETRY_WAITS = List.of(Duration.ofSeconds(10), Duration.ofSeconds(30));
    static final String SILENT_DETAIL = "O robô gravou, mas não chegou som da reunião. Use a extensão nesta reunião.";
    /** Quantas vezes o robô tenta entrar quando a falha não tem motivo na tela (rede, página lenta) e quanto espera. */
    static final int JOIN_ATTEMPTS = 2;
    static final Duration JOIN_RETRY_WAIT = Duration.ofSeconds(10);
    /** Se o aviso no chat não sai, tenta de novo a cada {@code NOTICE_RETRY} por até {@code NOTICE_GIVE_UP}. */
    static final Duration NOTICE_RETRY = Duration.ofSeconds(10);
    static final Duration NOTICE_GIVE_UP = Duration.ofMinutes(1);
    /** De quanto em quanto tempo o robô lê o painel de pessoas enquanto grava (quem saiu antes também participou). */
    static final Duration PARTICIPANTS_EVERY = Duration.ofSeconds(60);
    static final String UPLOAD_FAILED_DETAIL = "O robô gravou, mas não conseguiu entregar o áudio.";
    private static final List<String> CHROMIUM_ARGS = List.of(
            "--no-sandbox", "--disable-dev-shm-usage", "--autoplay-policy=no-user-gesture-required",
            "--disable-blink-features=AutomationControlled", "--use-fake-ui-for-media-stream",
            "--disable-features=TranslateUI");
    /**
     * O Chromium trata {@code --mute-audio} como ligado só por estar na linha de comando, qualquer que seja o valor
     * ({@code --mute-audio=false} também silencia). Tirar o padrão do Playwright e não passar a chave nenhuma é o que
     * deixa o som da reunião chegar ao sink da sessão (sessão 8 de 17/12 gravou em silêncio).
     */
    static final List<String> IGNORED_DEFAULT_ARGS = List.of("--mute-audio");

    private final BotConfig config;
    private final SessionBackend api;
    private final Supplier<Instant> clock;
    private final Consumer<Duration> sleeper;
    private final GoogleSession google;

    public BotRunner(BotConfig config, SessionBackend api) {
        this(config, api, GoogleSession.NONE);
    }

    public BotRunner(BotConfig config, SessionBackend api, GoogleSession google) {
        this(config, api, Instant::now, BotRunner::sleep, google);
    }

    /** Para os testes: relógio e espera trocáveis, para simular minutos de reunião sem esperar. */
    BotRunner(BotConfig config, SessionBackend api, Supplier<Instant> clock, Consumer<Duration> sleeper) {
        this(config, api, clock, sleeper, GoogleSession.NONE);
    }

    BotRunner(BotConfig config, SessionBackend api, Supplier<Instant> clock, Consumer<Duration> sleeper, GoogleSession google) {
        this.google = google;
        this.config = config;
        this.api = api;
        this.clock = clock;
        this.sleeper = sleeper;
    }

    /**
     * Opções do Chromium. O {@code env} do Playwright SUBSTITUI o ambiente inteiro do navegador, então ele recebe o
     * ambiente do robô (DISPLAY do Xvfb, XDG_RUNTIME_DIR do PulseAudio, HOME) mais o {@code PULSE_SINK} da sessão.
     * Só com o PULSE_SINK o Chromium abria sem tela e caía com "Missing X server or $DISPLAY" (#355).
     */
    static BrowserType.LaunchOptions launchOptions(boolean headless, Map<String, String> baseEnv, String sink) {
        return new BrowserType.LaunchOptions().setHeadless(headless).setArgs(CHROMIUM_ARGS)
                .setIgnoreDefaultArgs(IGNORED_DEFAULT_ARGS).setEnv(browserEnv(baseEnv, sink));
    }

    /**
     * Abre e fecha o Chromium com as mesmas opções de uma sessão, sem entrar em reunião. O robô roda isso na partida:
     * se o navegador não abre (sem tela, sem biblioteca, sem memória), ele para com o erro no log em vez de pegar
     * sessões e marcar cada uma como ERRO (#355).
     */
    static void checkBrowser(boolean headless, Map<String, String> baseEnv) {
        try (Playwright pw = Playwright.create(); Browser browser = pw.chromium().launch(launchOptions(headless, baseEnv, null))) {
            browser.newPage().close();
        }
    }

    /**
     * Teste de som na partida: o Chromium toca um tom de 1 s num sink só do teste, o ffmpeg grava e mede o volume.
     * Devolve o volume máximo em dB (vazio se não deu para medir). Lança {@link java.io.IOException} se o PulseAudio
     * não responde, porque aí nenhuma sessão consegue gravar.
     */
    static java.util.OptionalDouble checkSound(boolean headless, Map<String, String> baseEnv, Path workDir)
            throws java.io.IOException, InterruptedException {
        try (AudioRecorder recorder = new AudioRecorder(0, workDir)) {
            String sink = recorder.createSink();
            try (Playwright pw = Playwright.create(); Browser browser = pw.chromium().launch(launchOptions(headless, baseEnv, sink))) {
                Page page = browser.newPage();
                recorder.start();
                page.evaluate("""
                    () => new Promise((done) => {
                      const ctx = new AudioContext();
                      const osc = ctx.createOscillator();
                      osc.frequency.value = 440;
                      osc.connect(ctx.destination);
                      osc.start();
                      setTimeout(() => { osc.stop(); ctx.close(); done(); }, 1500);
                    })""");
                Path audio = recorder.stop();
                java.util.OptionalDouble db = audio == null ? java.util.OptionalDouble.empty() : recorder.maxVolume(audio);
                recorder.discard();
                return db;
            }
        }
    }

    /**
     * Ambiente do navegador: o do robô, com o sink da sessão quando houver. O som da reunião sai no sink
     * ({@code PULSE_SINK}) e o microfone é o monitor do sink mudo da sessão ({@code PULSE_SOURCE}): só silêncio.
     */
    static Map<String, String> browserEnv(Map<String, String> baseEnv, String sink) {
        Map<String, String> env = new HashMap<>(baseEnv);
        if (sink != null && !sink.isBlank()) {
            env.put("PULSE_SINK", sink);
            env.put("PULSE_SOURCE", AudioRecorder.micSinkName(sink) + ".monitor");
        }
        return env;
    }

    static MeetingBot platform(String name) {
        return switch (name) {
            case "MEET" -> new GoogleMeetBot();
            case "TEAMS" -> new TeamsBot();
            case "ZOOM" -> new ZoomBot();
            default -> throw new IllegalArgumentException("Plataforma desconhecida: " + name);
        };
    }

    public void run(ApiClient.Claim claim) {
        run(claim, Duration.ofMinutes(claim.maxMinutes()), Duration.ofMinutes(claim.admitTimeoutMinutes()));
    }

    /** Como {@link #run(ApiClient.Claim)}, com o tempo máximo gravando e o de espera em qualquer unidade (o ensaio usa segundos). */
    public void run(ApiClient.Claim claim, Duration maxRecording, Duration admitTimeout) {
        long id = claim.sessionId();
        log.info("Sessão {}: entrando em {} ({})", id, claim.platform(), claim.title());
        SessionMachine machine = new SessionMachine(clock.get(), maxRecording, admitTimeout, ALONE_GRACE);
        MeetingBot bot = platform(claim.platform());
        try (AudioRecorder recorder = new AudioRecorder(id, config.workDir()); Playwright pw = Playwright.create()) {
            String sink = recorder.createSink();
            try (Browser browser = pw.chromium().launch(launchOptions(config.headless(), System.getenv(), sink))) {
                Browser.NewContextOptions options = new Browser.NewContextOptions().setLocale("en-US").setViewportSize(1280, 720);
                boolean signedIn = "MEET".equals(claim.platform()) && google.apply(options, clock.get());
                BrowserContext context = browser.newContext(options);
                Page page = context.newPage();
                try {
                    session(claim, machine, bot, page, recorder);
                } finally {
                    if (signedIn) google.save(context);   // os cookies do Google se renovam; guardar evita o login vencer
                }
            }
        } catch (Exception e) {
            log.error("Sessão {} falhou fora da reunião", id, e);
            safeReport(id, "ERRO", "O robô não conseguiu iniciar o navegador ou o gravador de áudio.");
        }
    }

    /** Entra, grava e encerra numa página já aberta. Separado de {@link #run} para testar sem navegador. */
    Outcome session(ApiClient.Claim claim, SessionMachine machine, MeetingBot bot, Page page, AudioRecorder recorder)
            throws InterruptedException {
        PeopleSeen people = new PeopleSeen(claim, bot, page);
        Speakers speakers = new Speakers(claim, bot, page);
        SoundWatch sound = new SoundWatch();
        Step last = drive(claim, machine, bot, page, recorder, people, speakers, sound);
        // Se a interrupção chegou depois de o laço já ter terminado, limpa o sinal aqui também: sair da chamada, fechar
        // o ffmpeg com "q" e enviar o áudio esperam, e falhariam na hora com a thread interrompida.
        Thread.interrupted();
        finish(claim, last, machine, bot, page, recorder, people, speakers);
        if (last.outcome() == Outcome.UPLOAD) log.info("Sessão {}: som da chamada: {}", claim.sessionId(), sound.summary());
        return last.outcome();
    }

    /** Laço principal: devolve o passo que encerrou a sessão. */
    private Step drive(ApiClient.Claim claim, SessionMachine machine, MeetingBot bot, Page page, AudioRecorder recorder,
                       PeopleSeen people, Speakers speakers, SoundWatch sound) {
        long id = claim.sessionId();
        Instant lastProbe = clock.get();
        Step failed = join(claim, machine, bot, page, recorder, speakers);
        if (failed != null) return failed;
        CountLog counts = new CountLog(id, bot, page);
        Instant lastBeat = clock.get();
        ChatNotice notice = new ChatNotice(id, bot, page);
        while (true) {
            Instant now = clock.get();
            Step step = Step.NONE;
            try {
                if (stopRequested(id)) step = machine.on(Signal.SHUTDOWN, now);
                if (!step.changed()) step = poll(machine, bot, page, now);
                if (!step.changed() && Duration.between(lastBeat, now).compareTo(HEARTBEAT) >= 0) {
                    lastBeat = now;
                    if (heartbeat(id, machine.phase())) step = machine.on(Signal.STOP_REQUESTED, now);
                }
                if (!step.changed()) {
                    List<String> chat = machine.phase() == Phase.RECORDING ? bot.newChatMessages(page) : List.of();
                    if (chat.stream().anyMatch(ChatCommands::isOptOut)) step = machine.on(Signal.OPT_OUT_COMMAND, now);
                }
                if (!step.changed() && machine.phase() == Phase.RECORDING && !recorder.isRecording()) {
                    log.error("Sessão {}: o ffmpeg parou no meio da gravação", id);
                    step = machine.on(Signal.RECORDER_FAILED, now);
                }
                if (!step.changed()) {
                    int others = machine.phase() == Phase.RECORDING ? counts.read(now) : -1;
                    step = machine.tick(now, others);
                }
            } catch (RuntimeException e) {
                if (stopRequested(id)) {
                    step = machine.on(Signal.SHUTDOWN, now);   // a interrupção derrubou a chamada ao navegador
                } else {
                    log.warn("Sessão {}: erro no navegador: {}", id, e.getMessage());
                    screenshot(page, id, "erro");
                    step = machine.on(Signal.ERROR, now);
                }
            }
            if (step.changed()) {
                step = apply(id, step, machine, bot, page, recorder, speakers);
                if (step.finished()) return step;
                lastBeat = now;
            }
            if (machine.phase() == Phase.RECORDING) {
                notice.post(clock.get());   // o robô se anuncia antes de qualquer coisa
                if (people.read(clock.get(), false)) machine.othersSeen();   // o painel mostrou alguém além do robô
                speakers.tick(clock.get());
                Instant t = clock.get();
                if (speakers.spokeSince(t.minus(SPEAKING_MEANS_PRESENT))) machine.othersSeen();   // alguém falando na tela
                if (Duration.between(lastProbe, t).compareTo(SOUND_EVERY) >= 0) {
                    lastProbe = t;
                    if (speakers.spokeSince(t.minus(SOUND_EVERY)) && sound.record(recorder.probeMaxVolume(SOUND_PROBE_SECONDS))) {
                        log.error("Sessão {}: o Meet mostra gente falando, mas o som da chamada não chega ao gravador ({} medições"
                                + " seguidas em silêncio). Roteamento: {}", id, SoundWatch.ALERT_AFTER, recorder.routingDebug());
                        screenshot(page, id, "som-mudo");
                        int moved = recorder.rescueOrphanInputs();
                        log.warn("Sessão {}: movi {} entrada(s) de som perdida(s) para o gravador desta sessão", id, moved);
                    }
                }
            }
            try {
                sleeper.accept(LOOP);
            } catch (RuntimeException e) {
                if (!Thread.currentThread().isInterrupted()) throw e;   // interrompida na espera: a próxima volta encerra a sessão
            }
        }
    }

    /** O sinal da falha de entrada: o motivo que a tela mostra, ou o erro genérico. */
    private Signal joinFailure(ApiClient.Claim claim, MeetingBot bot, Page page) {
        long id = claim.sessionId();
        MeetingBot.JoinProblem problem;
        try {
            problem = bot.joinProblem(page);
        } catch (RuntimeException e) {
            problem = MeetingBot.JoinProblem.UNKNOWN;
        }
        if (problem != MeetingBot.JoinProblem.UNKNOWN) log.warn("Sessão {}: a tela diz o motivo: {}", id, problem);
        return switch (problem) {
            case INVALID_LINK -> Signal.INVALID_LINK;
            case SIGN_IN_REQUIRED -> accountSignedOut(claim) ? Signal.ACCOUNT_SIGNED_OUT : Signal.SIGN_IN_REQUIRED;
            case UNKNOWN -> Signal.ERROR;
        };
    }

    /** No Meet, a conta do robô está configurada mas sem login: é isso que a pessoa e o log precisam saber (#405). */
    private boolean accountSignedOut(ApiClient.Claim claim) {
        if (!"MEET".equals(claim.platform()) || !google.configured() || google.signedIn(clock.get())) return false;
        log.error("Sessão {}: o Meet pediu login e a conta Google do robô está sem login. Rode login-google (docs/deploy.md).",
                claim.sessionId());
        return true;
    }

    /**
     * Entra na reunião. Se a falha não tem motivo na tela (rede da VPS piscou, página lenta), tenta de novo depois de
     * {@link #JOIN_RETRY_WAIT}, até {@link #JOIN_ATTEMPTS} vezes; link inválido ou reunião só com login não mudam
     * numa segunda tentativa. Devolve null se entrou, ou o passo que encerrou a sessão.
     */
    private Step join(ApiClient.Claim claim, SessionMachine machine, MeetingBot bot, Page page, AudioRecorder recorder,
                      Speakers speakers) {
        long id = claim.sessionId();
        for (int attempt = 1; ; attempt++) {
            Signal signal;
            if (attempt > 1 && stopRequested(id)) {
                signal = Signal.SHUTDOWN;
            } else {
                try {
                    bot.join(page, claim.meetingUrl(), claim.botName());
                    if (attempt > 1) log.info("Sessão {}: entrei na tentativa {}", id, attempt);
                    if (config.trial()) screenshot(page, id, "entrando");
                    return null;
                } catch (RuntimeException e) {
                    signal = stopRequested(id) ? Signal.SHUTDOWN : joinFailure(claim, bot, page);
                    if (signal == Signal.ERROR && attempt < JOIN_ATTEMPTS) {
                        log.warn("Sessão {}: não consegui entrar na tentativa {} ({}); tento de novo em {} s",
                                id, attempt, e.getMessage(), JOIN_RETRY_WAIT.toSeconds());
                        try {
                            sleeper.accept(JOIN_RETRY_WAIT);
                        } catch (RuntimeException ie) {
                            if (!Thread.currentThread().isInterrupted()) throw ie;   // a próxima volta vira desligamento
                        }
                        continue;
                    }
                    log.warn("Sessão {}: não consegui entrar: {}", id, e.getMessage());
                    screenshot(page, id, "entrada");
                }
            }
            Step step = machine.on(signal, clock.get());
            apply(id, step, machine, bot, page, recorder, speakers);
            return step;
        }
    }

    /**
     * O processo está desligando: o pool interrompeu a thread da sessão. Limpa o sinal ao ver, porque informar a API,
     * sair da chamada, fechar o ffmpeg e enviar o áudio falhariam na hora com a thread interrompida; a thread termina
     * logo depois e o pool já está parando, então o sinal não faz falta a mais ninguém.
     */
    private static boolean stopRequested(long id) {
        if (!Thread.interrupted()) return false;
        log.info("Sessão {}: o robô está desligando; encerrando a sessão", id);
        return true;
    }

    /** Lê a tela e a traduz em sinal para a máquina. */
    private Step poll(SessionMachine machine, MeetingBot bot, Page page, Instant now) {
        return switch (bot.state(page)) {
            case LOBBY -> machine.on(Signal.IN_LOBBY, now);
            case IN_CALL -> machine.on(Signal.ADMITTED, now);
            case DENIED -> machine.on(Signal.DENIED, now);
            case REMOVED -> machine.on(Signal.REMOVED, now);
            case ENDED -> machine.on(Signal.MEETING_ENDED, now);
            case UNKNOWN -> machine.on(Signal.OUT_OF_CALL, now);   // só conta gravando
            case GONE -> machine.on(Signal.BROWSER_GONE, now);
        };
    }

    /**
     * Executa o passo. Ao começar a gravar, liga o gravador antes de informar GRAVANDO; se ele não liga nem na
     * segunda tentativa, devolve o passo de erro do gravador no lugar (e o robô não se anuncia no chat). O aviso no
     * chat sai logo depois, no laço, pelo {@link ChatNotice}.
     */
    private Step apply(long id, Step step, SessionMachine machine, MeetingBot bot, Page page, AudioRecorder recorder,
                       Speakers speakers) {
        if (step.phase() == Phase.RECORDING && !startRecorder(id, recorder, speakers)) {
            step = machine.on(Signal.RECORDER_FAILED, clock.get());
        }
        if (step.report() != null && REPORTABLE.contains(step.report())) safeReport(id, step.report(), step.detail());
        if (config.trial() && step.report() != null) screenshot(page, id, step.report().toLowerCase().replace('_', '-'));
        if (SessionMachine.OUT_OF_CALL_DETAIL.equals(step.detail())) {
            log.warn("Sessão {}: a tela ficou fora da chamada por {} s sem estado reconhecido; encerrando como fim da reunião",
                    id, SessionMachine.OUT_OF_CALL_GRACE.toSeconds());
            screenshot(page, id, "fora-da-chamada");   // provável tela de fim com texto novo, para ajustar os seletores
        }
        if (SessionMachine.BROWSER_GONE_RECORDING_DETAIL.equals(step.detail())
                || SessionMachine.BROWSER_GONE_BEFORE_DETAIL.equals(step.detail())) {
            log.error("Sessão {}: a aba do navegador fechou ou travou: {}", id, step.detail());   // sem tela para screenshot
        }
        if (SessionMachine.NO_LOBBY_DETAIL.equals(step.detail())) {
            log.warn("Sessão {}: o tempo de admissão acabou sem o robô chegar à sala de espera", id);
            screenshot(page, id, "sem-sala-de-espera");   // a tela que o robô não reconheceu, para ajustar os seletores
        }
        return step;
    }

    /**
     * O aviso de que o robô está gravando. Se o chat falha (ainda carregando, painel fechado, Teams demorando), tenta
     * de novo a cada {@link #NOTICE_RETRY} por até {@link #NOTICE_GIVE_UP}, sem segurar a gravação. Se nunca sai,
     * guarda um screenshot e registra um erro: a reunião está sendo gravada sem aviso.
     */
    private final class ChatNotice {
        private final long id;
        private final MeetingBot bot;
        private final Page page;
        private Instant first;
        private Instant last;
        private boolean done;

        ChatNotice(long id, MeetingBot bot, Page page) {
            this.id = id;
            this.bot = bot;
            this.page = page;
        }

        void post(Instant now) {
            if (done || (last != null && Duration.between(last, now).compareTo(NOTICE_RETRY) < 0)) return;
            if (first == null) first = now;
            last = now;
            try {
                bot.sendChat(page, config.chatNotice());
                done = true;
                if (!first.equals(now)) log.info("Sessão {}: o aviso no chat saiu na nova tentativa", id);
            } catch (RuntimeException e) {
                log.warn("Sessão {}: não consegui postar o aviso no chat: {}", id, e.getMessage());
                if (Duration.between(first, now).compareTo(NOTICE_GIVE_UP) >= 0) {
                    done = true;
                    screenshot(page, id, "aviso-chat");
                    log.error("Sessão {}: o aviso no chat não saiu em {} s; a reunião está sendo gravada SEM AVISO",
                            id, NOTICE_GIVE_UP.toSeconds());
                }
            }
        }
    }

    /**
     * Quem apareceu no painel de pessoas durante a gravação, juntando as leituras (quem saiu antes também participou).
     * Só é enviado à API quando a reunião é guardada; se o painel nunca deu para ler, não manda nada.
     */
    /**
     * Lê quantas pessoas há na chamada além do robô e deixa rastro no log: o número uma vez por minuto (ou quando muda)
     * e, na primeira vez que não dá para contar, os botões da tela e uma captura, para ajustar os seletores do Meet.
     */
    private final class CountLog {
        private final long id;
        private final MeetingBot bot;
        private final Page page;
        private Integer lastLogged;
        private Instant lastLog;
        private boolean debugged;

        CountLog(long id, MeetingBot bot, Page page) {
            this.id = id;
            this.bot = bot;
            this.page = page;
        }

        int read(Instant now) {
            int others = bot.othersCount(page);
            boolean changed = lastLogged == null || lastLogged != others;
            if (changed || Duration.between(lastLog, now).compareTo(PARTICIPANTS_EVERY) >= 0) {
                log.info("Sessão {}: pessoas na chamada além do robô = {}", id, others < 0 ? "não sei contar" : others);
                lastLogged = others;
                lastLog = now;
            }
            if (others < 0 && !debugged) {
                debugged = true;
                log.info("Sessão {}: botões na tela quando a contagem falhou: {}", id, bot.peopleDebug(page));
                screenshot(page, id, "contagem-desconhecida");
            }
            return others;
        }
    }

    private final class PeopleSeen {
        private final long id;
        private final String botName;
        private final MeetingBot bot;
        private final Page page;
        private final Set<String> keys = new HashSet<>();
        private final List<String> names = new ArrayList<>();
        private Instant last;
        /** Para o log quando o painel nunca deu nomes: quantas leituras, quantas vazias, quantas com erro e o último erro. */
        private int reads;
        private int empty;
        private int errors;
        private String lastError;
        private boolean debugged;

        PeopleSeen(ApiClient.Claim claim, MeetingBot bot, Page page) {
            this.id = claim.sessionId();
            this.botName = claim.botName();
            this.bot = bot;
            this.page = page;
        }

        /** Lê o painel de pessoas (no máximo uma vez por minuto). Verdadeiro se nesta leitura apareceu alguém além do robô. */
        boolean read(Instant now, boolean force) {
            if (!force && last != null && Duration.between(last, now).compareTo(PARTICIPANTS_EVERY) < 0) return false;
            last = now;
            List<String> found;
            reads++;
            try {
                found = bot.participantNames(page, botName);
            } catch (RuntimeException e) {
                errors++;
                lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
                found = List.of();
            }
            if (found.isEmpty()) {
                empty++;
                if (!debugged) {
                    // primeira leitura sem ninguém: o que a tela mostra, para ajustar os seletores do painel do Meet
                    debugged = true;
                    log.info("Sessão {}: o painel de pessoas veio vazio{}; botões na tela: {}", id,
                            lastError == null ? "" : " (erro: " + lastError + ")", bot.peopleDebug(page));
                    screenshot(page, id, "painel-pessoas-vazio");
                }
            }
            for (String name : found) {
                if (names.size() < Participants.MAX_NAMES && keys.add(name.toLowerCase(Locale.ROOT))) names.add(name);
            }
            return !found.isEmpty();
        }

        void send() {
            if (names.isEmpty()) {
                log.info("Sessão {}: não consegui ler o painel de pessoas ({} leitura(s): {} sem nomes, {} delas com erro{}); "
                        + "não envio participantes", id, reads, empty, errors, lastError == null ? "" : "; último erro: " + lastError);
                return;
            }
            try {
                api.reportParticipants(id, List.copyOf(names));
                log.info("Sessão {}: {} participante(s) enviados", id, names.size());
            } catch (Exception e) {
                log.warn("Sessão {}: a API não recebeu os participantes: {}", id, e.getMessage());
            }
        }
    }

    /**
     * Quem falou e quando (#443). O tempo conta de quando o ffmpeg começou a gravar, não da primeira leitura da tela,
     * que vem segundos depois (aviso no chat, painel de pessoas) e adiantava os nomes (#514). Na primeira volta gravando,
     * liga o observador; a cada {@link #SPEAKERS_EVERY} junta os trechos lidos; no fim manda tudo para a API, antes do áudio. Se depois de
     * {@link #SPEAKERS_SILENT} ninguém apareceu falando, deixa no log o que a tela mostra e uma captura.
     */
    private final class Speakers {
        private final long id;
        private final String botName;
        private final MeetingBot bot;
        private final Page page;
        private SpeakerTimeline timeline;
        private Instant started;
        private Instant lastRead;
        private boolean debugged;

        Speakers(ApiClient.Claim claim, MeetingBot bot, Page page) {
            this.id = claim.sessionId();
            this.botName = claim.botName();
            this.bot = bot;
            this.page = page;
        }

        /** O instante zero do áudio, que é também o zero dos nomes. */
        void recordingStarted(Instant at) {
            timeline = new SpeakerTimeline(at, botName);
            started = at;
        }

        void tick(Instant now) {
            if (lastRead == null) {
                lastRead = now;
                bot.watchSpeakers(page, botName);
                return;
            }
            if (Duration.between(lastRead, now).compareTo(SPEAKERS_EVERY) < 0) return;
            lastRead = now;
            timeline.add(bot.speakerTurns(page, false));
            if (!debugged && timeline.turns().isEmpty() && Duration.between(started, now).compareTo(SPEAKERS_SILENT) >= 0) {
                debugged = true;
                log.info("Sessão {}: ninguém apareceu falando na tela até agora ({})", id, bot.speakersDebug(page));
                screenshot(page, id, "quem-fala");
            }
        }

        /** O Meet mostrou alguém (além do robô) falando de {@code since} para cá? */
        boolean spokeSince(Instant since) {
            if (timeline == null) return false;
            long ms = Duration.between(started, since).toMillis();
            return timeline.turns().stream().anyMatch(t -> t.endMs() >= ms);
        }

        void send() {
            if (lastRead == null) return;   // o observador da tela nem chegou a ligar
            timeline.add(bot.speakerTurns(page, true));
            List<SpeakerTimeline.Turn> turns = timeline.turns();
            if (turns.isEmpty()) {
                log.info("Sessão {}: não li na tela quem falou; a transcrição fica com Falante 1, 2... ({})",
                        id, bot.speakersDebug(page));
                return;
            }
            try {
                api.reportSpeakers(id, turns);
                log.info("Sessão {}: {} trecho(s) de fala de {} pessoa(s) enviados", id, turns.size(), timeline.people());
            } catch (Exception e) {
                log.warn("Sessão {}: a API não recebeu quem falou: {}", id, e.getMessage());
            }
        }
    }

    /** Liga o ffmpeg, com uma segunda tentativa. Falso se ele não ficou rodando. */
    private boolean startRecorder(long id, AudioRecorder recorder, Speakers speakers) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                recorder.start();
                Instant startedAt = clock.get();
                if (recorder.isRecording()) {
                    speakers.recordingStarted(startedAt);
                    return true;
                }
                log.error("Sessão {}: o ffmpeg parou logo ao iniciar (tentativa {})", id, attempt);
            } catch (Exception e) {
                log.error("Sessão {}: ffmpeg não iniciou (tentativa {})", id, attempt, e);
            }
        }
        return false;
    }

    private void finish(ApiClient.Claim claim, Step last, SessionMachine machine, MeetingBot bot, Page page, AudioRecorder recorder,
                        PeopleSeen people, Speakers speakers) throws InterruptedException {
        long id = claim.sessionId();
        Outcome outcome = last.outcome();
        if (outcome == Outcome.UPLOAD) {
            people.read(clock.get(), true);   // quem ainda está na chamada, antes de sair
            people.send();
            speakers.send();
        }
        if (outcome == Outcome.OPT_OUT) {
            try {
                bot.sendChat(page, "Tudo certo: o Ouvira saiu e apagou esta gravação.");
            } catch (RuntimeException ignored) {
                // sair e apagar importam mais que a confirmação
            }
        }
        if (config.trial()) screenshot(page, id, "saindo");
        try {
            bot.leave(page);
        } catch (RuntimeException e) {
            log.debug("Sessão {}: não consegui clicar em sair: {}", id, e.getMessage());
        }
        Path audio = recorder.stop();
        Instant emptySince = machine.emptySince();
        if (outcome == Outcome.UPLOAD && emptySince != null) {
            // A espera de sala vazia (ou fora da chamada) não é reunião: não entra no áudio nem na duração.
            recorder.trimEnd(audio, Duration.between(emptySince, clock.get()));
        }
        switch (outcome) {
            case UPLOAD -> upload(id, audio, recorder, SessionMachine.RECORDER_FAILED_DETAIL.equals(last.detail()));
            case OPT_OUT -> {
                recorder.discard();
                try {
                    api.optOut(id);
                } catch (Exception e) {
                    log.error("Sessão {}: a API não confirmou o opt-out; o áudio local já foi apagado", id, e);
                }
            }
            case DISCARD -> recorder.discard();
            case NOT_ADMITTED, FAILED -> recorder.discard();
        }
        log.info("Sessão {} terminou: {} (regra: {})", id, outcome,
                machine.exitRule() == null ? "sem regra registrada" : machine.exitRule());
    }

    /** O arquivo inteiro ficou abaixo de {@link AudioRecorder#SILENCE_DB}? Se não deu para medir, segue como gravado. */
    private static boolean silent(long id, AudioRecorder recorder, Path audio) {
        var db = recorder.maxVolume(audio);
        if (db.isEmpty() || db.getAsDouble() >= AudioRecorder.SILENCE_DB) return false;
        log.error("Sessão {}: a gravação chegou em silêncio (volume máximo {} dB); o som da reunião não chegou ao gravador",
                id, db.getAsDouble());
        return true;
    }

    /** {@code recorderFailed}: o erro do gravador já foi informado; sem áudio, não há o que acrescentar. */
    private void upload(long id, Path audio, AudioRecorder recorder, boolean recorderFailed) {
        if (audio == null) {
            if (!recorderFailed) safeReport(id, "ERRO", "O robô entrou, mas não gravou nenhum áudio.");
            return;
        }
        if (!recorderFailed && silent(id, recorder, audio)) {
            // envia mesmo assim (pode haver fala baixa que valha), mas a pessoa fica sabendo por que a transcrição veio vazia
            safeReport(id, "ERRO", SILENT_DETAIL);
        }
        int attempts = UPLOAD_RETRY_WAITS.size() + 1;
        Exception last = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                long meetingId = api.uploadAudio(id, audio);
                if (api.keepsAudio()) return;   // ensaio: o áudio fica na pasta de trabalho para a pessoa ouvir
                log.info("Sessão {}: áudio enviado na tentativa {} de {} (reunião {})", id, attempt, attempts, meetingId);
                recorder.discard();
                return;
            } catch (Exception e) {
                last = e;
                if (attempt < attempts) {
                    Duration wait = UPLOAD_RETRY_WAITS.get(attempt - 1);
                    log.warn("Sessão {}: envio do áudio falhou na tentativa {} de {} ({}); tento de novo em {} s",
                            id, attempt, attempts, e.getMessage(), wait.toSeconds());
                    sleeper.accept(wait);
                }
            }
        }
        log.error("Sessão {}: envio do áudio falhou nas {} tentativas; guardado em {}", id, attempts, config.debugDir(), last);
        try {
            Files.createDirectories(config.debugDir());
            Files.move(audio, config.debugDir().resolve("pendente-" + audio.getFileName()));
        } catch (Exception moveError) {
            log.error("Sessão {}: nem consegui guardar o áudio pendente", id, moveError);
        }
        safeReport(id, "ERRO", UPLOAD_FAILED_DETAIL);
    }

    private boolean heartbeat(long id, Phase phase) {
        String status = switch (phase) {
            case JOINING -> "ENTRANDO";
            case WAITING -> "SALA_DE_ESPERA";
            default -> "GRAVANDO";
        };
        try {
            return api.report(id, status, null);
        } catch (Exception e) {
            log.warn("Sessão {}: a API não respondeu ao sinal de vida: {}", id, e.getMessage());
            return false;   // não derruba a gravação por causa de uma falha de rede
        }
    }

    private void safeReport(long id, String status, String detail) {
        try {
            api.report(id, status, detail);
        } catch (Exception e) {
            log.warn("Sessão {}: não consegui informar {}: {}", id, status, e.getMessage());
        }
    }

    private void screenshot(Page page, long id, String why) {
        try {
            Files.createDirectories(config.debugDir());
            Path file = config.debugDir().resolve("sessao-" + id + "-" + why + "-" + clock.get().getEpochSecond() + ".png");
            page.screenshot(new Page.ScreenshotOptions().setPath(file).setFullPage(true));
            log.info("Sessão {}: screenshot em {}", id, file);
        } catch (Exception e) {
            log.debug("Sessão {}: sem screenshot: {}", id, e.getMessage());
        }
    }

    private static void sleep(Duration d) {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrompido", e);
        }
    }
}
