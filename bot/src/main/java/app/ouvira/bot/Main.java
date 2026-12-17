package app.ouvira.bot;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ouvira Notetaker. Pergunta à API, de tempos em tempos, se há reunião para entrar ({@code POST /claim}); a API
 * é quem decide a ordem e o limite de robôs ao mesmo tempo. Cada sessão roda numa thread própria, com o seu
 * Chromium, o seu sink de áudio e o seu ffmpeg.
 */
public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);
    /** Quanto o desligamento espera as sessões saírem da reunião e enviarem o áudio (menos que o stop_grace_period). */
    static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(60);

    private Main() {}

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "login-google".equals(args[0])) {
            System.exit(GoogleLogin.run(System.getenv()));
            return;
        }
        BotConfig config = BotConfig.fromEnv(System.getenv());
        if (config.trial()) {
            System.exit(runTrial(config));
            return;
        }
        ApiClient api = new ApiClient(config.apiUrl(), config.apiToken());
        BotRunner runner = new BotRunner(config, api, GoogleSession.fromEnv(System.getenv()));
        ExecutorService pool = Executors.newFixedThreadPool(config.maxConcurrent());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> stopSessions(pool, SHUTDOWN_WAIT), "desligamento"));
        startDebugCleanup(new DebugCleaner(config));
        startPendingUploads(new PendingUploads(config.debugDir(), api));
        try {
            BotRunner.checkBrowser(config.headless(), System.getenv());
            log.info("Navegador conferido: o Chromium abre nesta máquina (DISPLAY={})", System.getenv("DISPLAY"));
        } catch (RuntimeException e) {
            log.error("O Chromium não abre nesta máquina; o robô não vai pegar sessões. Veja o erro abaixo.", e);
            System.exit(1);
            return;
        }
        try {
            java.util.OptionalDouble db = BotRunner.checkSound(config.headless(), System.getenv(), config.workDir());
            if (db.isPresent() && db.getAsDouble() > AudioRecorder.SILENCE_DB) {
                log.info("Som conferido: o que o Chromium toca chega ao gravador (volume máximo {} dB)", Math.round(db.getAsDouble()));
            } else {
                log.error("Teste de som: o que o Chromium toca NÃO chegou ao gravador ({}); as reuniões vão sair em silêncio",
                        db.isPresent() ? Math.round(db.getAsDouble()) + " dB" : "sem medida");
            }
        } catch (java.io.IOException e) {
            log.error("O PulseAudio não responde; o robô não vai pegar sessões. Veja o erro abaixo.", e);
            System.exit(1);
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (RuntimeException e) {
            log.error("Teste de som não rodou: {}", e.getMessage());
        }
        GoogleSession google = GoogleSession.fromEnv(System.getenv());
        if (!google.configured()) log.info("Sem conta Google do robô (BOT_GOOGLE_STATE): o robô entra no Meet como convidado sem conta");
        else if (google.signedIn(java.time.Instant.now())) log.info("Conta Google do robô com login: o robô entra no Meet logado");
        else log.error("A conta Google do robô está sem login: o Meet não vai deixar o robô entrar. Rode login-google (docs/deploy.md).");
        log.info("Ouvira Notetaker no ar: API {}, até {} robôs ao mesmo tempo", config.apiUrl(), config.maxConcurrent());
        new ClaimLoop(api::claim, runner::run, config.maxConcurrent(), config.pollEvery(), pool, Main::sleep,
                Heartbeat.fromEnv(System.getenv())).run();
    }

    /**
     * Desligamento: interrompe as sessões (cada uma sai da chamada, fecha o gravador e envia o que gravou) e espera
     * até {@code wait} por elas. Devolve se todas terminaram a tempo.
     */
    static boolean stopSessions(ExecutorService pool, Duration wait) {
        log.info("Desligando: encerrando as sessões em andamento");
        pool.shutdownNow();
        try {
            if (pool.awaitTermination(wait.toMillis(), TimeUnit.MILLISECONDS)) return true;
            log.warn("Desligando: alguma sessão não terminou em {} s", wait.toSeconds());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    /** Limpa os screenshots velhos na subida e depois uma vez por dia, numa thread que não segura o processo. */
    private static void startDebugCleanup(DebugCleaner cleaner) {
        ScheduledExecutorService daily = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "limpeza-diagnostico");
            t.setDaemon(true);
            return t;
        });
        daily.scheduleAtFixedRate(() -> {
            try {
                cleaner.clean();
            } catch (RuntimeException e) {
                log.warn("Limpeza de diagnóstico falhou: {}", e.getMessage());
            }
        }, 0, 1, TimeUnit.DAYS);
    }

    /** Reenvia o áudio que ficou pendente na subida e depois de hora em hora, numa thread que não segura o processo. */
    private static void startPendingUploads(PendingUploads pending) {
        ScheduledExecutorService hourly = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "reenvio-pendentes");
            t.setDaemon(true);
            return t;
        });
        hourly.scheduleAtFixedRate(() -> {
            try {
                pending.retry();
            } catch (RuntimeException e) {
                log.warn("Reenvio de pendentes falhou: {}", e.getMessage());
            }
        }, 0, 1, TimeUnit.HOURS);
    }

    /** Quem recebe o que a sessão informa: no ensaio, só o log (a {@link ApiClient} nem é criada). */
    static SessionBackend backendFor(BotConfig config) {
        return config.trial() ? new TrialBackend() : new ApiClient(config.apiUrl(), config.apiToken());
    }

    /** Modo de ensaio: uma sessão só, no link de BOT_TRIAL_URL, sem API. Devolve o código de saída do processo. */
    static int runTrial(BotConfig config) {
        ApiClient.Claim claim;
        try {
            claim = Trial.claim(config, System.currentTimeMillis() / 1000);
        } catch (IllegalArgumentException e) {
            log.error(e.getMessage());
            return 2;
        }
        if (claim.platform().equals("ZOOM")) {
            log.error("Ensaio: o robô ainda não entra no Zoom (precisa de token OBF e revisão do app no Zoom Marketplace). "
                    + "Teste com um link do Google Meet ou do Microsoft Teams.");
            return 2;
        }
        log.info("Ensaio do robô: {} em {}, grava até {} s depois de admitido, espera a admissão por até {} min. Nada vai para a API.",
                claim.platform(), claim.meetingUrl(), config.trialRecording().toSeconds(), config.trialAdmitTimeout().toMinutes());
        log.info("Ensaio: áudio em {}, screenshots em {}", config.workDir(), config.debugDir());
        new BotRunner(config, backendFor(config)).run(claim, config.trialRecording(), config.trialAdmitTimeout());
        log.info("Ensaio: fase SAIU. Confira os screenshots em {} e o áudio em {}", config.debugDir(), config.workDir());
        return 0;
    }

    private static void sleep(Duration d) throws InterruptedException {
        Thread.sleep(d.toMillis());
    }
}
