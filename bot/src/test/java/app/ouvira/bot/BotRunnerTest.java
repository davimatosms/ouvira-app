package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.SessionMachine.Outcome;
import app.ouvira.bot.platform.GoogleMeetBot;
import app.ouvira.bot.platform.MeetingBot;
import app.ouvira.bot.platform.MeetingBot.PageState;
import app.ouvira.bot.platform.TeamsBot;
import app.ouvira.bot.platform.ZoomBot;
import com.microsoft.playwright.Page;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/**
 * O {@link BotRunner} do início ao fim de uma sessão, sem navegador, sem ffmpeg e sem rede: plataforma, gravador e
 * API falsos, e um relógio que anda 2 s a cada volta do laço em vez de esperar de verdade.
 */
@Timeout(10)
class BotRunnerTest {

    private static final Instant T0 = Instant.parse("2026-12-16T13:00:00Z");
    private static final Duration MAX = Duration.ofMinutes(60);
    private static final Duration ADMIT = Duration.ofMinutes(5);

    @TempDir
    Path dir;

    private Instant now = T0;
    private int loops;
    /** Volta do laço em que o "pool" interrompe a thread da sessão, como no desligamento (-1 = nunca). */
    private int interruptAtLoop = -1;
    private final List<Duration> sleeps = new ArrayList<>();
    private final FakeBackend api = new FakeBackend();
    private final FakeMeeting meeting = new FakeMeeting();
    private GoogleSession google = GoogleSession.NONE;

    {
        meeting.clock = () -> now;
    }

    @Test
    void caminhoFelizEntraEsperaGravaEnviaOAudio() throws Exception {
        meeting.states(PageState.LOBBY, PageState.LOBBY, PageState.IN_CALL, PageState.IN_CALL, PageState.ENDED);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of("SALA_DE_ESPERA", "GRAVANDO"), api.statuses());
        assertEquals(1, recorder.starts, "grava só depois de admitido");
        assertEquals(List.of(BotConfig.DEFAULT_NOTICE), meeting.sent, "o robô se anuncia no chat ao começar a gravar");
        assertEquals(List.of(recorder.output()), api.uploads);
        assertTrue(recorder.discarded, "depois de enviado, o áudio local é apagado");
        assertTrue(meeting.left);
    }

    @Test
    void primeiroNaSalaEsperaAlguemEntrarAntesDeContarSozinho() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.others = 0;   // entrou antes de todo mundo e ninguém veio

        assertEquals(Outcome.UPLOAD, run(recorder(true), Duration.ofMinutes(10)));

        assertTrue(Duration.between(T0, now).compareTo(Duration.ofMinutes(10)) >= 0, "só saiu no tempo máximo, não pelos 30 s");
    }

    @Test
    void sozinhoNaChamadaSaiDepoisDoAloneGrace() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.othersFirst.add(2);   // alguém esteve na chamada e saiu
        meeting.others = 0;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        Duration alone = Duration.between(T0, now);
        assertTrue(alone.compareTo(BotRunner.ALONE_GRACE) >= 0, "não sai antes do ALONE_GRACE");
        assertTrue(alone.compareTo(BotRunner.ALONE_GRACE.plusSeconds(10)) < 0, "sai logo depois do ALONE_GRACE, foi " + alone);
        assertEquals(List.of(recorder.output()), api.uploads);
        assertTrue(meeting.left);
        assertTrue(recorder.trimmed != null && recorder.trimmed.compareTo(BotRunner.ALONE_GRACE) >= 0,
                "a espera de sala vazia sai do fim do áudio, foi " + recorder.trimmed);
    }

    @Test
    void alguemFalandoNaTelaSeguraORoboMesmoComOPainelContandoZero() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.othersFirst.add(2);
        meeting.others = 0;                                       // o painel passou a contar errado
        meeting.speaking.add(new Object[] {"Ana Souza", 0L, 600L});   // mas a tela mostra a Ana falando

        assertEquals(Outcome.UPLOAD, run(recorder(true), Duration.ofMinutes(5)));

        assertTrue(Duration.between(T0, now).compareTo(Duration.ofMinutes(5)) >= 0,
                "não saiu pelos 30 s de sala vazia enquanto havia gente falando");
    }

    @Test
    void depoisQueParamDeFalarASalaVaziaVoltaAValer() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.othersFirst.add(2);
        meeting.others = 0;
        meeting.speaking.add(new Object[] {"Ana Souza", 0L, 60L});

        assertEquals(Outcome.UPLOAD, run(recorder(true), Duration.ofMinutes(10)));

        Duration took = Duration.between(T0, now);
        assertTrue(took.compareTo(Duration.ofSeconds(60)) > 0 && took.compareTo(Duration.ofMinutes(3)) < 0,
                "saiu logo depois que a fala acabou, foi " + took);
    }

    @Test
    void semConseguirContarAsPessoasNaoSaiPorFicarSozinho() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.others = -1;

        assertEquals(Outcome.UPLOAD, run(recorder(true), Duration.ofMinutes(10)));

        assertTrue(Duration.between(T0, now).compareTo(Duration.ofMinutes(10)) >= 0, "só saiu no tempo máximo");
    }

    @Test
    void mandaOSinalDeVidaEnquantoGrava() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.others = 3;

        run(recorder(true), Duration.ofMinutes(2));

        long beats = api.statuses().stream().filter("GRAVANDO"::equals).count();
        assertTrue(beats >= 5, "GRAVANDO ao entrar e a cada 20 s, veio " + api.statuses());
    }

    @Test
    void quandoAPessoaTiraORoboDescartaOAudio() throws Exception {
        meeting.states(PageState.IN_CALL);
        api.stopRequested = true;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.DISCARD, run(recorder));

        assertTrue(api.uploads.isEmpty());
        assertTrue(recorder.discarded);
    }

    @Test
    void removidoDaChamadaApagaOAudioSemEnviar() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.IN_CALL, PageState.REMOVED);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.DISCARD, run(recorder));

        assertTrue(api.uploads.isEmpty(), "nada sobe para a API");
        assertTrue(recorder.discarded, "o áudio local é apagado");
        assertTrue(api.statuses().contains("REMOVIDO"), "a API fica sabendo: " + api.statuses());
    }

    @Test
    void falhaNaEntradaInformaErroENaoGrava() throws Exception {
        meeting.joinError = new IllegalStateException("Não encontrei na tela: campo de nome do Meet");
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.FAILED, run(recorder));

        assertEquals(List.of("ERRO: O robô não conseguiu entrar nesta reunião."), api.reports);
        assertEquals(BotRunner.JOIN_ATTEMPTS, meeting.joinAttempts, "tentou de novo antes de desistir");
        assertEquals(List.of(BotRunner.JOIN_RETRY_WAIT), sleeps, "esperou entre as tentativas");
        assertEquals(0, recorder.starts);
        assertTrue(api.uploads.isEmpty());
        assertTrue(recorder.discarded);
    }

    @Test
    void linkInvalidoNaEntradaDizOQueFazer() throws Exception {
        meeting.joinError = new IllegalStateException("Não encontrei na tela: campo de nome do Meet");
        meeting.joinProblem = MeetingBot.JoinProblem.INVALID_LINK;

        assertEquals(Outcome.FAILED, run(recorder(true)));

        assertEquals(List.of("ERRO: " + SessionMachine.INVALID_LINK_DETAIL), api.reports);
        assertEquals(1, meeting.joinAttempts, "link inválido não muda numa segunda tentativa");
    }

    @Test
    void reuniaoSoComLoginDizOQueFazer() throws Exception {
        meeting.joinError = new IllegalStateException("Não encontrei na tela: campo de nome do Teams");
        meeting.joinProblem = MeetingBot.JoinProblem.SIGN_IN_REQUIRED;

        assertEquals(Outcome.FAILED, run(recorder(true)));

        assertEquals(List.of("ERRO: " + SessionMachine.SIGN_IN_REQUIRED_DETAIL), api.reports);
        assertEquals(1, meeting.joinAttempts);
    }

    @Test
    void contaGoogleDoRoboSemLoginDizIssoEmVezDeCulparAReuniao() throws Exception {
        meeting.joinError = new IllegalStateException("Não encontrei na tela: campo de nome ou botão de entrar do Meet");
        meeting.joinProblem = MeetingBot.JoinProblem.SIGN_IN_REQUIRED;
        google = new GoogleSession(dir.resolve("google/state.json"));   // configurada, mas o login-google ainda não rodou

        assertEquals(Outcome.FAILED, run(recorder(true)));

        assertEquals(List.of("ERRO: " + SessionMachine.ACCOUNT_SIGNED_OUT_DETAIL), api.reports);
    }

    @Test
    void motivoQueNaoDaParaLerFicaNoErroDeHoje() throws Exception {
        meeting.joinError = new IllegalStateException("Não encontrei na tela: campo de nome do Meet");
        meeting.joinProblemError = new RuntimeException("Target closed");

        assertEquals(Outcome.FAILED, run(recorder(true)));

        assertEquals(List.of("ERRO: O robô não conseguiu entrar nesta reunião."), api.reports);
    }

    @Test
    void entradaQueFalhaUmaVezEDepoisFuncionaGravaNormal() throws Exception {
        meeting.joinError = new IllegalStateException("Timeout 60000ms exceeded");
        meeting.joinErrorTimes = 1;
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(2, meeting.joinAttempts);
        assertEquals(BotRunner.JOIN_RETRY_WAIT, sleeps.get(0));
        assertFalse(api.statuses().contains("ERRO"), api.reports.toString());
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void desligamentoNaEsperaEntreTentativasDeEntradaNaoTentaDeNovo() throws Exception {
        meeting.joinError = new IllegalStateException("Timeout 60000ms exceeded");
        interruptAtLoop = 1;

        assertEquals(Outcome.FAILED, run(recorder(true)));

        assertEquals(1, meeting.joinAttempts);
        assertEquals(List.of("ERRO: " + SessionMachine.SHUTDOWN_BEFORE_DETAIL), api.reports);
    }

    @Test
    void anfitriaoRecusaInformaNaoAdmitido() throws Exception {
        meeting.states(PageState.LOBBY, PageState.DENIED);

        assertEquals(Outcome.NOT_ADMITTED, run(recorder(false)));

        assertEquals(List.of("SALA_DE_ESPERA", "NAO_ADMITIDO"), api.statuses());
        assertTrue(api.uploads.isEmpty());
    }

    @Test
    void telaDeFimNaoReconhecidaEncerraEmDoisMinutosEEnviaOAudio() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.IN_CALL, PageState.UNKNOWN);   // a reunião acabou numa tela nova
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        Duration recorded = Duration.between(T0, now);
        assertTrue(recorded.compareTo(SessionMachine.OUT_OF_CALL_GRACE) >= 0, "não encerra antes da tolerância, foi " + recorded);
        assertTrue(recorded.compareTo(SessionMachine.OUT_OF_CALL_GRACE.plusSeconds(30)) < 0,
                "encerra logo depois, e não no tempo máximo de " + MAX + "; foi " + recorded);
        assertEquals(List.of("GRAVANDO"), api.statuses().stream().distinct().toList(), "sem ERRO: é um fim normal");
        assertEquals(List.of(recorder.output()), api.uploads);
        assertTrue(meeting.left);
    }

    @Test
    void navegadorQueCaiGravandoEncerraNaHoraEEnviaOAudioComOMotivo() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.IN_CALL, PageState.GONE);   // a aba travou no meio da reunião
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertTrue(Duration.between(T0, now).compareTo(Duration.ofSeconds(30)) < 0,
                "não grava 2 minutos de silêncio antes de encerrar; foi " + Duration.between(T0, now));
        assertEquals("ERRO: " + SessionMachine.BROWSER_GONE_RECORDING_DETAIL, api.reports.get(api.reports.size() - 1));
        assertEquals(List.of(recorder.output()), api.uploads, "o que foi gravado até a queda é enviado");
    }

    @Test
    void navegadorQueCaiNaSalaDeEsperaFalhaSemEsperarATolerancia() throws Exception {
        meeting.states(PageState.LOBBY, PageState.GONE);

        assertEquals(Outcome.FAILED, run(recorder(false)));

        assertEquals("ERRO: " + SessionMachine.BROWSER_GONE_BEFORE_DETAIL, api.reports.get(api.reports.size() - 1));
        assertTrue(Duration.between(T0, now).compareTo(ADMIT) < 0, "não espera o tempo de admissão inteiro");
        assertTrue(api.uploads.isEmpty());
    }

    @Test
    void telaDesconhecidaAteOFimDaEsperaInformaErroSemCulparOAnfitriao() throws Exception {
        meeting.states(PageState.UNKNOWN);

        assertEquals(Outcome.FAILED, run(recorder(false)));

        assertEquals("ERRO: " + SessionMachine.NO_LOBBY_DETAIL, api.reports.get(api.reports.size() - 1));
        assertEquals(List.of("ENTRANDO", "ERRO"), api.statuses().stream().distinct().toList(), "sinal de vida e depois o erro");
        assertTrue(Duration.between(T0, now).compareTo(ADMIT) >= 0, "esperou o tempo de admissão inteiro");
        assertTrue(api.uploads.isEmpty());
        assertTrue(meeting.sent.isEmpty(), "não se anuncia no chat sem estar gravando");
    }

    @Test
    void salaDeEsperaAteOFimDaEsperaContinuaNaoAdmitido() throws Exception {
        meeting.states(PageState.LOBBY);

        assertEquals(Outcome.NOT_ADMITTED, run(recorder(false)));

        assertEquals(List.of("SALA_DE_ESPERA", "NAO_ADMITIDO"), api.statuses().stream().distinct().toList());
        assertTrue(api.reports.get(api.reports.size() - 1).contains("Ninguém admitiu"), api.reports.toString());
    }

    @Test
    void comandoDeSaidaNoChatApagaTudo() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.chat.add(List.of("oi"));
        meeting.chat.add(List.of("/sair-ouvira"));
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.OPT_OUT, run(recorder));

        assertEquals(List.of(1L), api.optOuts);
        assertTrue(api.uploads.isEmpty());
        assertTrue(recorder.discarded);
        assertEquals("Tudo certo: o Ouvira saiu e apagou esta gravação.", meeting.sent.get(meeting.sent.size() - 1));
    }

    @Test
    void entrouMasNaoGravouNadaInformaErro() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);

        assertEquals(Outcome.UPLOAD, run(recorder(false)));

        assertTrue(api.reports.contains("ERRO: O robô entrou, mas não gravou nenhum áudio."), api.reports.toString());
        assertTrue(api.uploads.isEmpty());
    }

    @Test
    void falhaNoEnvioGuardaOAudioNaPastaDeDepuracao() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        api.uploadError = new IOException("API fora do ar");
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertTrue(Files.exists(dir.resolve("debug").resolve("pendente-sessao-1.ogg")));
        assertFalse(recorder.discarded, "o áudio não enviado não pode ser apagado");
        assertEquals(3, api.uploadAttempts);
        assertEquals("ERRO: " + BotRunner.UPLOAD_FAILED_DETAIL, api.reports.get(api.reports.size() - 1));
        assertEquals(BotRunner.UPLOAD_RETRY_WAITS, sleeps.subList(sleeps.size() - 2, sleeps.size()),
                "as esperas entre tentativas passam pelo sleeper");
    }

    @Test
    void envioQueFalhaUmaVezEDepoisFuncionaEnviaEApaga() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        api.uploadFailures = 1;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(2, api.uploadAttempts);
        assertEquals(List.of(recorder.output()), api.uploads);
        assertTrue(recorder.discarded, "enviado: sai da pasta de trabalho");
        assertFalse(Files.exists(dir.resolve("debug").resolve("pendente-sessao-1.ogg")));
        assertFalse(api.reports.contains("ERRO: " + BotRunner.UPLOAD_FAILED_DETAIL));
        assertEquals(Duration.ofSeconds(10), sleeps.get(sleeps.size() - 1));
    }

    @Test
    void envioQueFalhaDuasVezesEDepoisFuncionaEnviaEApaga() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        api.uploadFailures = 2;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(3, api.uploadAttempts);
        assertEquals(List.of(recorder.output()), api.uploads);
        assertTrue(recorder.discarded);
        assertFalse(api.reports.contains("ERRO: " + BotRunner.UPLOAD_FAILED_DETAIL));
        assertEquals(BotRunner.UPLOAD_RETRY_WAITS, sleeps.subList(sleeps.size() - 2, sleeps.size()));
    }

    @Test
    void envioQueFalhaTresVezesGuardaPendenteEInformaErro() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        api.uploadFailures = 3;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(3, api.uploadAttempts);
        assertTrue(api.uploads.isEmpty());
        assertTrue(Files.exists(dir.resolve("debug").resolve("pendente-sessao-1.ogg")));
        assertFalse(recorder.discarded);
        assertEquals("ERRO: " + BotRunner.UPLOAD_FAILED_DETAIL, api.reports.get(api.reports.size() - 1));
    }

    @Test
    void erroDoNavegadorDuranteAGravacaoAindaEnviaOAudio() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.others = 2;
        meeting.othersError = new RuntimeException("Target closed");

        assertEquals(Outcome.UPLOAD, run(recorder(true)));

        assertTrue(api.reports.contains("ERRO: O robô teve um problema e saiu; usei o áudio gravado até ali."), api.reports.toString());
        assertEquals(1, api.uploads.size());
    }

    @Test
    void gravadorQueNaoIniciaDuasVezesInformaErroESai() throws Exception {
        meeting.states(PageState.IN_CALL);
        FakeRecorder recorder = recorder(true);
        recorder.startErrors = 2;

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(2, recorder.starts, "tenta uma segunda vez antes de desistir");
        assertEquals(List.of("ERRO: " + SessionMachine.RECORDER_FAILED_DETAIL), api.reports, "não fica como GRAVANDO");
        assertTrue(meeting.sent.isEmpty(), "não se anuncia no chat se não está gravando");
        assertTrue(meeting.left, "sai da reunião");
        assertTrue(api.uploads.isEmpty());
        assertTrue(loops < 5, "sai logo, não fica na reunião até o fim: " + loops + " voltas");
    }

    @Test
    void gravadorQueFalhaUmaVezEDepoisIniciaSegueNormal() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.IN_CALL, PageState.ENDED);
        FakeRecorder recorder = recorder(true);
        recorder.startErrors = 1;

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(2, recorder.starts);
        assertEquals(List.of("GRAVANDO"), api.statuses());
        assertEquals(List.of(BotConfig.DEFAULT_NOTICE), meeting.sent);
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void ffmpegQueMorreNoMeioInformaErroSaiEEnviaOQueGravou() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.others = 3;
        FakeRecorder recorder = recorder(true);
        recorder.diesAfterChecks = 10;

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals("ERRO: " + SessionMachine.RECORDER_FAILED_DETAIL, api.reports.get(api.reports.size() - 1));
        assertEquals("GRAVANDO", api.statuses().get(0));
        assertTrue(meeting.left);
        assertEquals(List.of(recorder.output()), api.uploads, "envia o áudio parcial");
        assertTrue(Duration.between(T0, now).compareTo(Duration.ofMinutes(1)) < 0, "sai logo depois que o ffmpeg morre");
    }

    @Test
    void ffmpegQueMorreSemTerGravadoNadaSoInformaOErroDoGravador() throws Exception {
        meeting.states(PageState.IN_CALL);
        FakeRecorder recorder = recorder(false);
        recorder.diesAfterChecks = 3;

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of("GRAVANDO", "ERRO: " + SessionMachine.RECORDER_FAILED_DETAIL), api.reports);
        assertTrue(api.uploads.isEmpty());
        assertTrue(meeting.left);
    }

    @AfterEach
    void limpaInterrupcao() {
        Thread.interrupted();   // não deixa um teste que falhou interromper o próximo
    }

    @Test
    void desligamentoGravandoSaiEnviaOAudioParcialEInformaOMotivo() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.others = 3;
        interruptAtLoop = 5;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of("GRAVANDO", "ERRO: " + SessionMachine.SHUTDOWN_RECORDING_DETAIL), api.reports);
        assertTrue(meeting.left, "sai da chamada");
        assertFalse(recorder.isRecording(), "fecha o gravador");
        assertEquals(List.of(recorder.output()), api.uploads, "envia o áudio parcial");
        assertEquals(5, loops, "encerra na volta seguinte à interrupção");
        assertFalse(Thread.currentThread().isInterrupted());
    }

    @Test
    void desligamentoNaSalaDeEsperaSoSaiSemAudio() throws Exception {
        meeting.states(PageState.LOBBY);
        interruptAtLoop = 3;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.FAILED, run(recorder));

        assertEquals(List.of("SALA_DE_ESPERA", "ERRO: " + SessionMachine.SHUTDOWN_BEFORE_DETAIL), api.reports);
        assertEquals(0, recorder.starts);
        assertTrue(api.uploads.isEmpty());
        assertTrue(meeting.left);
    }

    @Test
    void desligamentoNoMeioDeUmaChamadaAoNavegadorNaoViraErroDoNavegador() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.interruptInOthers = true;
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals("ERRO: " + SessionMachine.SHUTDOWN_RECORDING_DETAIL, api.reports.get(api.reports.size() - 1));
        assertEquals(List.of(recorder.output()), api.uploads);
        assertTrue(meeting.left);
    }

    @Test
    void gravacaoEmSilencioEnviaOAudioEInformaPorQue() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        FakeRecorder recorder = recorder(true);
        recorder.volume = java.util.OptionalDouble.of(-91.0);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals("ERRO: " + BotRunner.SILENT_DETAIL, api.reports.get(api.reports.size() - 1));
        assertEquals(List.of(recorder.output()), api.uploads, "envia mesmo assim");
    }

    @Test
    void gravacaoComSomSegueNormal() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        FakeRecorder recorder = recorder(true);
        recorder.volume = java.util.OptionalDouble.of(-12.3);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of("GRAVANDO"), api.statuses());
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void semConseguirMedirOVolumeSegueNormal() throws Exception {
        meeting.states(PageState.IN_CALL, PageState.ENDED);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of("GRAVANDO"), api.statuses());
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void avisoNoChatQueFalhaDuasVezesETentadoDeNovoESaiUmaVez() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.chatFailures = 2;

        assertEquals(Outcome.UPLOAD, run(recorder(true), Duration.ofMinutes(3)));

        assertEquals(List.of(BotConfig.DEFAULT_NOTICE), meeting.sent, "o aviso sai uma vez só");
        assertEquals(3, meeting.chatAttempts.size(), "duas falhas e um envio, veio " + meeting.chatAttempts);
        assertEquals(BotRunner.NOTICE_RETRY, Duration.between(meeting.chatAttempts.get(0), meeting.chatAttempts.get(1)));
        assertEquals(BotRunner.NOTICE_RETRY, Duration.between(meeting.chatAttempts.get(1), meeting.chatAttempts.get(2)));
        assertEquals(List.of("GRAVANDO"), api.statuses().stream().distinct().toList(), "a gravação seguiu enquanto isso");
    }

    @Test
    void avisoNoChatQueNuncaSaiParaDeTentarDepoisDeUmMinutoESegueGravando() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.chatFailures = -1;

        assertEquals(Outcome.UPLOAD, run(recorder(true), Duration.ofMinutes(5)));

        assertTrue(meeting.sent.isEmpty());
        Instant first = meeting.chatAttempts.get(0);
        Instant last = meeting.chatAttempts.get(meeting.chatAttempts.size() - 1);
        assertEquals(BotRunner.NOTICE_GIVE_UP, Duration.between(first, last), "tenta por 1 minuto e para");
        assertEquals(7, meeting.chatAttempts.size(), "de 10 em 10 s, veio " + meeting.chatAttempts);
        assertTrue(Duration.between(T0, now).compareTo(Duration.ofMinutes(5)) >= 0, "seguiu gravando até o tempo máximo");
    }

    @Test
    void escolheAPlataformaPeloNome() {
        assertInstanceOf(GoogleMeetBot.class, BotRunner.platform("MEET"));
        assertInstanceOf(TeamsBot.class, BotRunner.platform("TEAMS"));
        assertInstanceOf(ZoomBot.class, BotRunner.platform("ZOOM"));
    }

    @Test
    void plataformaDesconhecidaLancaComONome() {
        var e = assertThrows(IllegalArgumentException.class, () -> BotRunner.platform("WEBEX"));
        assertEquals("Plataforma desconhecida: WEBEX", e.getMessage());
    }

    // ---- montagem ----

    private Outcome run(FakeRecorder recorder) throws InterruptedException {
        return run(recorder, MAX);
    }

    private Outcome run(FakeRecorder recorder, Duration maxRecording) throws InterruptedException {
        BotConfig config = new BotConfig("http://api:8080", "t", 1, Duration.ofSeconds(5), dir.resolve("work"),
                dir.resolve("debug"), true, BotConfig.DEFAULT_NOTICE, null, Duration.ofSeconds(60), ADMIT, 7);
        BotRunner runner = new BotRunner(config, api, () -> now, (Duration d) -> {
            if (++loops > 10_000) throw new AssertionError("o laço não terminou");
            if (loops == interruptAtLoop) {
                // o que o BotRunner.sleep de verdade faz ao ser interrompido
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrompido");
            }
            sleeps.add(d);
            now = now.plus(d);
        }, google);
        var claim = new ApiClient.Claim(1, "MEET", "https://meet.google.com/abc-defg-hij", "Ouvira Notetaker", "Reunião", 60, 5);
        SessionMachine machine = new SessionMachine(now, maxRecording, ADMIT, BotRunner.ALONE_GRACE);
        return runner.session(claim, machine, meeting, null, recorder);
    }

    private FakeRecorder recorder(boolean recordsAudio) throws IOException {
        FakeRecorder r = new FakeRecorder(dir.resolve("work"), recordsAudio);
        Files.createDirectories(dir.resolve("work"));
        return r;
    }

    /**
     * Gravador sem PulseAudio nem ffmpeg: escreve um arquivo de mentira quando "grava". {@code startErrors}: quantos
     * {@code start()} lançam antes de um dar certo; {@code diesAfterChecks}: depois de quantas conferências o
     * "ffmpeg" morre (-1 = nunca).
     */
    private static final class FakeRecorder extends AudioRecorder {
        private final boolean recordsAudio;
        int starts;
        int startErrors;
        Runnable onStart = () -> {};
        int diesAfterChecks = -1;
        int checks;
        boolean running;
        boolean discarded;
        /** O que a medição de volume devolve (vazio = não deu para medir, como sem ffmpeg). */
        java.util.OptionalDouble volume = java.util.OptionalDouble.empty();

        FakeRecorder(Path workDir, boolean recordsAudio) {
            super(1, workDir);
            this.recordsAudio = recordsAudio;
        }

        @Override
        public void start() throws IOException {
            starts++;
            onStart.run();
            if (startErrors-- > 0) throw new IOException("ffmpeg: Connection refused");
            running = true;
            if (recordsAudio) Files.writeString(output(), "ogg");
        }

        @Override
        public boolean isRecording() {
            if (running && diesAfterChecks >= 0 && checks++ >= diesAfterChecks) running = false;
            return running;
        }

        @Override
        public Path stop() throws InterruptedException {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("waitFor com a thread interrompida");
            running = false;
            return Files.exists(output()) ? output() : null;
        }

        @Override
        public java.util.OptionalDouble maxVolume(Path audio) {
            return volume;
        }

        /** O que a medição ao vivo devolve, e quantas vezes ela rodou. */
        java.util.OptionalDouble live = java.util.OptionalDouble.of(Double.NEGATIVE_INFINITY);
        int probes;

        @Override
        public java.util.OptionalDouble probeMaxVolume(int seconds) {
            probes++;
            return live;
        }

        @Override
        public String routingDebug() {
            return "sinks: teste";
        }

        int rescues;

        @Override
        public int rescueOrphanInputs() {
            rescues++;
            return 1;
        }

        /** O corte pedido no fim do áudio, se houve. */
        Duration trimmed;

        @Override
        public void trimEnd(Path audio, Duration tail) {
            trimmed = tail;
        }

        @Override
        public void discard() {
            discarded = true;
            super.discard();
        }

        @Override
        public void close() {}
    }

    /** API falsa: guarda o que o robô informou e enviou. */
    private static final class FakeBackend implements SessionBackend {
        final List<String> reports = new ArrayList<>();
        final List<Path> uploads = new ArrayList<>();
        final List<Long> optOuts = new ArrayList<>();
        final List<List<String>> participants = new ArrayList<>();
        IOException participantsError;
        boolean stopRequested;
        IOException uploadError;
        /** Quantas vezes o envio falha antes de funcionar (com {@code uploadError} nulo). */
        int uploadFailures;
        int uploadAttempts;

        /** O HttpClient da ApiClient lança na hora se a thread está interrompida. */
        private static void interruptedLikeHttpClient() throws InterruptedException {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("HttpClient.send com a thread interrompida");
        }

        List<String> statuses() {
            return reports.stream().map(r -> r.split(":", 2)[0]).toList();
        }

        @Override
        public boolean report(long sessionId, String status, String detail) throws InterruptedException {
            interruptedLikeHttpClient();
            reports.add(detail == null ? status : status + ": " + detail);
            return stopRequested;
        }

        @Override
        public long uploadAudio(long sessionId, Path audio) throws IOException, InterruptedException {
            interruptedLikeHttpClient();
            uploadAttempts++;
            if (uploadError != null) throw uploadError;
            if (uploadAttempts <= uploadFailures) throw new IOException("API reiniciando (tentativa " + uploadAttempts + ")");
            uploads.add(audio);
            return 42;
        }

        @Override
        public void optOut(long sessionId) {
            optOuts.add(sessionId);
        }

        @Override
        public void reportParticipants(long sessionId, List<String> names) throws IOException {
            if (participantsError != null) throw participantsError;
            participants.add(names);
        }

        final List<List<SpeakerTimeline.Turn>> speakers = new ArrayList<>();
        /** Quantos áudios já tinham sido enviados quando chegou quem falou (deve ser 0: os nomes vão antes). */
        final List<Integer> uploadsBeforeSpeakers = new ArrayList<>();

        @Override
        public void reportSpeakers(long sessionId, List<SpeakerTimeline.Turn> turns) {
            uploadsBeforeSpeakers.add(uploads.size());
            speakers.add(turns);
        }
    }

    /** Reunião falsa: a tela segue uma lista de estados (o último se repete). */
    private static final class FakeMeeting implements MeetingBot {
        private final Deque<PageState> states = new ArrayDeque<>(List.of(PageState.UNKNOWN));
        final Deque<List<String>> chat = new ArrayDeque<>();
        final List<String> sent = new ArrayList<>();
        RuntimeException joinError;
        MeetingBot.JoinProblem joinProblem = MeetingBot.JoinProblem.UNKNOWN;
        RuntimeException joinProblemError;
        /** Quantas entradas falham com {@code joinError} antes de uma dar certo (-1 = todas). */
        int joinErrorTimes = -1;
        int joinAttempts;
        RuntimeException othersError;
        /** Interrompe a thread no meio da contagem de pessoas, como um desligamento durante uma chamada ao navegador. */
        boolean interruptInOthers;
        int others = 2;
        /** Contagens lidas antes de {@code others} (uma por leitura), para simular quem entra e sai. */
        final Deque<Integer> othersFirst = new ArrayDeque<>();
        boolean left;
        /** Quantas vezes o envio ao chat falha antes de funcionar (-1 = sempre falha). */
        int chatFailures;
        final List<Instant> chatAttempts = new ArrayList<>();
        /** O que o painel de pessoas mostra a cada leitura (a última se repete). */
        final Deque<List<String>> people = new ArrayDeque<>(List.of(List.<String>of()));
        final List<Instant> peopleReads = new ArrayList<>();
        /** Relógio do teste, para registrar quando cada envio ao chat foi tentado. */
        java.util.function.Supplier<Instant> clock = () -> null;

        void states(PageState... sequence) {
            states.clear();
            states.addAll(List.of(sequence));
        }

        @Override
        public void join(Page page, String url, String botName) {
            joinAttempts++;
            if (joinError != null && (joinErrorTimes < 0 || joinAttempts <= joinErrorTimes)) throw joinError;
        }

        @Override
        public MeetingBot.JoinProblem joinProblem(Page page) {
            if (joinProblemError != null) throw joinProblemError;
            return joinProblem;
        }

        @Override
        public PageState state(Page page) {
            return states.size() > 1 ? states.poll() : states.peek();
        }

        @Override
        public int othersCount(Page page) {
            if (othersError != null) throw othersError;
            if (interruptInOthers) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Target closed");
            }
            if (!othersFirst.isEmpty()) return othersFirst.poll();
            return others;
        }

        @Override
        public void sendChat(Page page, String text) {
            onChat.run();
            chatAttempts.add(clock.get());
            if (chatFailures < 0 || chatAttempts.size() <= chatFailures) throw new IllegalStateException("chat ainda carregando");
            sent.add(text);
        }

        /** Roda a cada envio ao chat, para simular a demora entre o ffmpeg ligar e a primeira leitura da tela. */
        Runnable onChat = () -> {};
        Instant watchedAt;
        String watchedBotName;
        /** Trechos de fala que a tela mostra, em segundos depois do início do observador: {nome, início, fim}. */
        final List<Object[]> speaking = new ArrayList<>();
        int speakerDrains;

        @Override
        public void watchSpeakers(Page page, String botName) {
            watchedAt = clock.get();
            watchedBotName = botName;
        }

        @Override
        public List<app.ouvira.bot.platform.SpeakerTurn> speakerTurns(Page page, boolean flush) {
            speakerDrains++;
            if (watchedAt == null) return List.of();
            long base = watchedAt.toEpochMilli();
            List<app.ouvira.bot.platform.SpeakerTurn> out = new ArrayList<>();
            for (Object[] t : speaking) {
                out.add(new app.ouvira.bot.platform.SpeakerTurn((String) t[0], base + (long) t[1] * 1000, base + (long) t[2] * 1000));
            }
            speaking.clear();
            return out;
        }

        @Override
        public List<String> participantNames(Page page, String botName) {
            peopleReads.add(clock.get());
            return people.size() > 1 ? people.poll() : people.peek();
        }

        @Override
        public List<String> newChatMessages(Page page) {
            return chat.isEmpty() ? List.of() : chat.poll();
        }

        @Override
        public void leave(Page page) {
            if (Thread.currentThread().isInterrupted()) throw new IllegalStateException("navegador com a thread interrompida");
            left = true;
        }
    }

    /** Em chamada por cerca de {@code seconds} segundos (o laço anda 2 s por volta) e depois a reunião acaba. */
    private void inCallFor(int seconds) {
        List<PageState> states = new ArrayList<>(java.util.Collections.nCopies(seconds / 2, PageState.IN_CALL));
        states.add(PageState.ENDED);
        meeting.states(states.toArray(PageState[]::new));
    }

    @Test
    void enviaTodosQueApareceramNoPainelDuranteAGravacao() throws Exception {
        inCallFor(150);
        meeting.people.clear();
        meeting.people.add(List.of("Ana Souza", "Bruno"));
        meeting.people.add(List.of("ana souza", "Carla"));   // Bruno saiu, Carla entrou
        meeting.people.add(List.of("Carla"));
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of(List.of("Ana Souza", "Bruno", "Carla")), api.participants,
                "quem saiu antes também participou, e o mesmo nome não se repete");
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void lePainelDePessoasNoMaximoUmaVezPorMinutoEUmaUltimaAoSair() throws Exception {
        inCallFor(150);
        meeting.people.clear();
        meeting.people.add(List.of("Ana"));
        FakeRecorder recorder = recorder(true);

        run(recorder);

        List<Instant> reads = meeting.peopleReads;
        for (int i = 1; i < reads.size() - 1; i++) {
            Duration gap = Duration.between(reads.get(i - 1), reads.get(i));
            assertTrue(gap.compareTo(BotRunner.PARTICIPANTS_EVERY) >= 0, "abrir o painel tira o chat da tela; foi " + gap);
        }
        assertTrue(reads.size() >= 3, "lê ao começar, durante e na saída: " + reads);
        assertEquals(now, reads.get(reads.size() - 1), "a última leitura é na saída");
    }

    @Test
    void painelQueNuncaDeuParaLerNaoEnviaParticipantes() throws Exception {
        inCallFor(20);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertTrue(api.participants.isEmpty(), "sem lista, a API não manda o e-mail a ninguém");
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void falhaAoEnviarParticipantesNaoAtrapalhaOEnvioDoAudio() throws Exception {
        inCallFor(20);
        meeting.people.clear();
        meeting.people.add(List.of("Ana"));
        api.participantsError = new IOException("API reiniciando");
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void quemPedeParaSairNaoTemParticipantesEnviados() throws Exception {
        meeting.states(PageState.IN_CALL);
        meeting.people.clear();
        meeting.people.add(List.of("Ana"));
        meeting.chat.add(List.of("/sair-ouvira"));

        assertEquals(Outcome.OPT_OUT, run(recorder(true)));

        assertTrue(api.participants.isEmpty());
    }

    @Test
    void oNavegadorRecebeOAmbienteDoRoboMaisOSinkDaSessao() {
        var base = java.util.Map.of("DISPLAY", ":99", "XDG_RUNTIME_DIR", "/tmp/runtime-bot", "HOME", "/home/pwuser");

        var env = BotRunner.browserEnv(base, "ouvira_7");

        assertEquals(":99", env.get("DISPLAY"), "sem DISPLAY o Chromium com tela não abre (#355)");
        assertEquals("/tmp/runtime-bot", env.get("XDG_RUNTIME_DIR"), "o PulseAudio do robô fica aqui");
        assertEquals("/home/pwuser", env.get("HOME"));
        assertEquals("ouvira_7", env.get("PULSE_SINK"));
        assertEquals("ouvira_7_mudo.monitor", env.get("PULSE_SOURCE"),
                "o microfone do robô é um sink mudo, nunca o som da própria reunião");
    }

    @Test
    void semSinkONavegadorRecebeSoOAmbienteDoRobo() {
        var env = BotRunner.browserEnv(java.util.Map.of("DISPLAY", ":99"), null);

        assertEquals(java.util.Map.of("DISPLAY", ":99"), env);
    }

    @Test
    void asOpcoesDoNavegadorLevamOAmbienteInteiro() {
        var options = BotRunner.launchOptions(false, java.util.Map.of("DISPLAY", ":99"), "ouvira_1");

        assertEquals(java.util.Map.of("DISPLAY", ":99", "PULSE_SINK", "ouvira_1", "PULSE_SOURCE", "ouvira_1_mudo.monitor"), options.env);
        assertEquals(Boolean.FALSE, options.headless);
    }

    @Test
    void oNavegadorNaoSaiMudo() {
        var options = BotRunner.launchOptions(false, java.util.Map.of("DISPLAY", ":99"), "ouvira_1");

        assertTrue(options.args.stream().noneMatch(a -> a.startsWith("--mute-audio")), "qualquer --mute-audio silencia: " + options.args);
        assertEquals(List.of("--mute-audio"), options.ignoreDefaultArgs, "tira o --mute-audio padrão do Playwright");
    }

    @Test
    void mandaQuemFalouAntesDoAudioContandoDoInicioDaGravacao() throws Exception {
        inCallFor(150);
        meeting.speaking.add(new Object[] {"Ana Souza", 10L, 14L});
        meeting.speaking.add(new Object[] {"Ouvira Notetaker", 15L, 16L});   // o próprio robô não conta
        meeting.speaking.add(new Object[] {"Ana Souza", 14L, 20L});          // continuação junta com o trecho anterior
        meeting.speaking.add(new Object[] {"Bruno (You)", 21L, 25L});
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertNotNull(meeting.watchedAt, "o observador liga quando a gravação começa");
        assertEquals("Ouvira Notetaker", meeting.watchedBotName);
        assertEquals(List.of(List.of(
                new SpeakerTimeline.Turn("Ana Souza", 10_000, 20_000),
                new SpeakerTimeline.Turn("Bruno", 21_000, 25_000))), api.speakers);
        assertEquals(List.of(0), api.uploadsBeforeSpeakers, "os nomes chegam antes do áudio, para o processamento já usar");
        assertEquals(List.of(recorder.output()), api.uploads);
    }

    @Test
    void osNomesContamDoInicioDoAudioMesmoQueATelaDemoreASerLida() throws Exception {
        inCallFor(150);
        meeting.onChat = () -> now = now.plusSeconds(6);   // o ffmpeg já grava enquanto o robô se anuncia no chat
        meeting.speaking.add(new Object[] {"Ana Souza", 10L, 14L});   // 10 s depois da primeira leitura

        assertEquals(Outcome.UPLOAD, run(recorder(true)));

        assertEquals(List.of(List.of(new SpeakerTimeline.Turn("Ana Souza", 16_000, 20_000))), api.speakers,
                "a fala está em 16 s no arquivo de áudio, não em 10 s (#514)");
    }

    @Test
    void osNomesContamDaTentativaQueFicouGravando() throws Exception {
        inCallFor(150);
        FakeRecorder recorder = recorder(true);
        recorder.startErrors = 1;
        recorder.onStart = () -> now = now.plusSeconds(4);
        meeting.onChat = () -> now = now.plusSeconds(6);
        meeting.speaking.add(new Object[] {"Ana Souza", 10L, 14L});

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(2, recorder.starts);
        assertEquals(List.of(List.of(new SpeakerTimeline.Turn("Ana Souza", 16_000, 20_000))), api.speakers,
                "o tempo da primeira tentativa, que falhou, não entra na conta");
    }

    @Test
    void comGenteFalandoNaTelaConfereSeOSomChegaAoGravador() throws Exception {
        inCallFor(150);
        meeting.speaking.add(new Object[] {"Ana Souza", 10L, 20L});
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertTrue(recorder.probes >= 1, "mediu o som ao vivo porque a tela mostrou alguém falando");
        assertEquals(recorder.probes >= SoundWatch.ALERT_AFTER ? 1 : 0, recorder.rescues,
                "tenta trazer o som de volta uma vez, quando o aviso dispara");
        assertEquals(List.of(recorder.output()), api.uploads, "medir não atrapalha a gravação nem o envio");
    }

    @Test
    void semNinguemFalandoNaTelaNaoMedeOSom() throws Exception {
        inCallFor(150);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertEquals(0, recorder.probes, "sala quieta não é som perdido");
    }

    @Test
    void semNinguemFalandoNaTelaNaoMandaNada() throws Exception {
        inCallFor(150);
        FakeRecorder recorder = recorder(true);

        assertEquals(Outcome.UPLOAD, run(recorder));

        assertTrue(api.speakers.isEmpty(), "sem leitura, a transcrição fica com Falante 1, 2...");
        assertTrue(meeting.speakerDrains > 1, "lê a tela durante a gravação e uma última vez no fim");
        assertEquals(List.of(recorder.output()), api.uploads);
    }
}
