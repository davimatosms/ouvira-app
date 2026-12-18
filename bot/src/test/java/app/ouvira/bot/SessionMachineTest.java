package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.SessionMachine.Outcome;
import app.ouvira.bot.SessionMachine.Phase;
import app.ouvira.bot.SessionMachine.Signal;
import app.ouvira.bot.SessionMachine.Step;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionMachineTest {

    static final Instant T0 = Instant.parse("2026-12-07T12:00:00Z");
    SessionMachine m;

    @BeforeEach
    void setUp() {
        m = new SessionMachine(T0, Duration.ofHours(2), Duration.ofMinutes(10), Duration.ofSeconds(120));
    }

    static Instant at(long seconds) {
        return T0.plusSeconds(seconds);
    }

    @Test
    void caminhoFelizLobbyAdmissaoGravacaoEFimPorFicarSozinho() {
        Step lobby = m.on(Signal.IN_LOBBY, at(5));
        assertEquals(Phase.WAITING, lobby.phase());
        assertEquals("SALA_DE_ESPERA", lobby.report());

        Step admitted = m.on(Signal.ADMITTED, at(60));
        assertEquals(Phase.RECORDING, admitted.phase());
        assertEquals("GRAVANDO", admitted.report());

        assertFalse(m.tick(at(120), 3).changed(), "com gente na chamada continua gravando");
        assertFalse(m.tick(at(200), 0).changed(), "sozinho há 0 s");
        assertFalse(m.tick(at(300), 0).changed(), "sozinho há 100 s: ainda dentro da tolerância");
        Step end = m.tick(at(330), 0);
        assertEquals(Outcome.UPLOAD, end.outcome());
        assertEquals(Phase.FINISHED, m.phase());
    }

    @Test
    void alguemVoltarZeraAContagemDeSozinho() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(10), 0);
        m.tick(at(100), 2);   // voltou gente
        assertFalse(m.tick(at(200), 0).changed());
        assertFalse(m.tick(at(300), 0).changed());
        assertTrue(m.tick(at(330), 0).finished());
    }

    @Test
    void salaVaziaAntesDeAlguemEntrarNaoContaComoSozinho() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.tick(at(10), 0).changed(), "o robô chegou primeiro");
        assertFalse(m.tick(at(600), 0).changed(), "ninguém entrou ainda: a reunião não começou");
        m.tick(at(700), 1);                                     // alguém entrou
        assertFalse(m.tick(at(800), 0).changed(), "saiu agora: começa a contar");
        assertTrue(m.tick(at(920), 0).finished(), "sozinho pelo tempo de tolerância depois que alguém saiu");
    }

    @Test
    void ninguemApareceuEm15MinutosSaiSemEnviar() {
        m.on(Signal.ADMITTED, at(0));                           // entrou direto, robô no convite
        assertFalse(m.tick(at(60), 0).changed());
        assertFalse(m.tick(at(899), 0).changed(), "ainda dentro dos 15 min");
        Step end = m.tick(at(960), 0);
        assertEquals(Outcome.DISCARD, end.outcome(), "não há reunião para enviar");
        assertEquals("ERRO", end.report());
        assertEquals(SessionMachine.NOBODY_CAME_DETAIL, end.detail());
        assertTrue(m.exitRule().contains("ninguém além do robô"));
    }

    @Test
    void contagemIlegivelZeraORelogioDeNinguemApareceu() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(60), 0);
        m.tick(at(600), -1);                                    // pode ser gente que o robô não vê
        assertFalse(m.tick(at(960), 0).changed(), "recomeçou a contar em 960");
        assertFalse(m.tick(at(1800), 0).changed());
        assertTrue(m.tick(at(1860), 0).finished());
    }

    @Test
    void alguemNoPainelCancelaONinguemApareceu() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(60), 0);
        m.othersSeen();
        assertFalse(m.tick(at(1000), -1).changed(), "já teve gente: vale a regra de sala vazia, não a de ninguém apareceu");
    }

    @Test
    void salaVaziaGuardaQuandoAChamadaEsvaziou() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(10), 2);
        m.tick(at(100), 0);                                     // a última pessoa saiu
        assertTrue(m.tick(at(220), 0).finished());
        assertEquals(at(100), m.emptySince(), "o corte do áudio começa quando a sala esvaziou");
    }

    @Test
    void foraDaChamadaGuardaQuandoSaiu() {
        m.on(Signal.ADMITTED, at(0));
        m.on(Signal.OUT_OF_CALL, at(50));
        assertTrue(m.on(Signal.OUT_OF_CALL, at(170)).finished());
        assertEquals(at(50), m.emptySince());
    }

    @Test
    void fimPeloAnfitriaoNaoCortaNada() {
        m.on(Signal.ADMITTED, at(0));
        m.on(Signal.MEETING_ENDED, at(60));
        assertNull(m.emptySince());
    }

    @Test
    void naoSaiPorSozinhoQuandoNaoConsegueContar() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.tick(at(7000), -1).changed(), "contagem desconhecida (-1) nunca derruba o robô, só o tempo máximo");
    }

    @Test
    void contagemIlegivelDepoisQueAlguemEsteveNaSalaViraSalaVazia() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(10), 2);                                      // contou gente
        assertFalse(m.tick(at(100), -1).changed(), "a contagem sumiu: começa a contar o tempo ilegível");
        assertFalse(m.tick(at(270), -1).changed(), "menos de 3 min ilegível: não decide nada");
        assertFalse(m.tick(at(280), -1).changed(), "3 min ilegível: passa a valer como sozinho, com a tolerância");
        assertFalse(m.tick(at(390), -1).changed(), "ainda dentro da tolerância de sala vazia (120 s neste teste)");
        assertTrue(m.tick(at(400), -1).finished(), "3 min ilegível e mais a tolerância: sala vazia");
    }

    @Test
    void contagemQueVoltaZeraOTempoIlegivel() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(10), 2);
        m.tick(at(100), -1);
        m.tick(at(250), 1);                                     // voltou a contar
        assertFalse(m.tick(at(300), -1).changed());
        assertFalse(m.tick(at(470), -1).changed(), "o relógio recomeçou em 300");
    }

    @Test
    void painelDePessoasValeComoGenteNaSala() {
        m.on(Signal.ADMITTED, at(0));
        m.othersSeen();                                         // a contagem nunca funcionou, mas o painel mostrou alguém
        assertFalse(m.tick(at(60), -1).changed());
        m.othersSeen();                                         // ainda há gente: o relógio ilegível recomeça
        assertFalse(m.tick(at(240), -1).changed(), "visto no painel há pouco: não sai");
        assertFalse(m.tick(at(420), -1).changed(), "3 min sem ninguém no painel: começa a tolerância");
        assertTrue(m.tick(at(540), -1).finished(), "3 min ilegível e mais a tolerância: sala vazia");
    }

    @Test
    void painelAntesDeGravarNaoConta() {
        m.othersSeen();
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.tick(at(7000), -1).changed(), "ninguém visto durante a gravação: só o tempo máximo");
    }

    @Test
    void foraDaChamadaPorDoisMinutosEncerraComoFimDaReuniao() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.on(Signal.OUT_OF_CALL, at(100)).changed(), "uma tela recarregando não derruba a gravação");
        assertFalse(m.on(Signal.OUT_OF_CALL, at(219)).changed());

        Step s = m.on(Signal.OUT_OF_CALL, at(220));

        assertEquals(Outcome.UPLOAD, s.outcome(), "o áudio gravado vai para a transcrição, como num fim normal");
        assertNull(s.report(), "para a pessoa é um fim de reunião comum");
        assertEquals(SessionMachine.OUT_OF_CALL_DETAIL, s.detail());
    }

    @Test
    void voltarAChamadaZeraAContagemDeForaDaChamada() {
        m.on(Signal.ADMITTED, at(0));
        m.on(Signal.OUT_OF_CALL, at(100));
        assertFalse(m.on(Signal.ADMITTED, at(150)).changed(), "já estava gravando");
        assertFalse(m.on(Signal.OUT_OF_CALL, at(200)).changed());
        assertFalse(m.on(Signal.OUT_OF_CALL, at(300)).changed(), "conta de novo a partir de 200 s");
        assertTrue(m.on(Signal.OUT_OF_CALL, at(320)).finished());
    }

    @Test
    void esperaOuRecusaDuranteAGravacaoContamComoForaDaChamada() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.on(Signal.IN_LOBBY, at(100)).changed(), "não volta a informar SALA_DE_ESPERA");
        assertFalse(m.on(Signal.DENIED, at(160)).changed(), "nem vira NAO_ADMITIDO depois de gravar");
        assertEquals(Phase.RECORDING, m.phase());

        Step s = m.on(Signal.IN_LOBBY, at(220));

        assertEquals(Outcome.UPLOAD, s.outcome(), "2 minutos sem a chamada: encerra como fim da reunião");
        assertEquals(SessionMachine.OUT_OF_CALL_DETAIL, s.detail());
    }

    @Test
    void foraDaChamadaAntesDeGravarNaoContaNada() {
        assertFalse(m.on(Signal.OUT_OF_CALL, at(10)).changed());
        assertFalse(m.on(Signal.OUT_OF_CALL, at(500)).changed(), "antes de entrar, quem decide é o tempo de admissão");
        assertEquals(Phase.JOINING, m.phase());
    }

    @Test
    void entraDireitoSemSalaDeEspera() {
        assertEquals(Phase.RECORDING, m.on(Signal.ADMITTED, at(3)).phase());
    }

    @Test
    void naoAdmitidoNoTempoLimite() {
        m.on(Signal.IN_LOBBY, at(5));
        assertFalse(m.tick(at(599), -1).changed());
        Step s = m.tick(at(600), -1);
        assertEquals(Outcome.NOT_ADMITTED, s.outcome());
        assertEquals("NAO_ADMITIDO", s.report());
        assertTrue(s.detail().contains("admitiu"));
    }

    @Test
    void semChegarASalaDeEsperaNoTempoLimiteEErroENaoNaoAdmitido() {
        assertFalse(m.tick(at(599), -1).changed());
        Step s = m.tick(at(600), -1);
        assertEquals(Outcome.FAILED, s.outcome());
        assertEquals("ERRO", s.report());
        assertEquals(SessionMachine.NO_LOBBY_DETAIL, s.detail());
        assertFalse(s.detail().contains("admitiu"), "o anfitrião não teve chance de admitir");
    }

    @Test
    void anfitriaoRecusouAEntrada() {
        m.on(Signal.IN_LOBBY, at(5));
        Step s = m.on(Signal.DENIED, at(20));
        assertEquals(Outcome.NOT_ADMITTED, s.outcome());
        assertEquals("NAO_ADMITIDO", s.report());
    }

    @Test
    void removidoDuranteAGravacaoDescartaOQueGravou() {
        // #349: tirar o robô da chamada vale como /sair-ouvira; a política promete que nada é guardado
        m.on(Signal.ADMITTED, at(0));
        Step s = m.on(Signal.REMOVED, at(500));
        assertEquals(Outcome.DISCARD, s.outcome());
        assertEquals("REMOVIDO", s.report());
    }

    @Test
    void removidoNaSalaDeEsperaNaoTemAudio() {
        m.on(Signal.IN_LOBBY, at(5));
        assertEquals(Outcome.NOT_ADMITTED, m.on(Signal.REMOVED, at(30)).outcome());
    }

    @Test
    void reuniaoEncerradaPeloAnfitriaoSobeOAudio() {
        m.on(Signal.ADMITTED, at(0));
        Step s = m.on(Signal.MEETING_ENDED, at(900));
        assertEquals(Outcome.UPLOAD, s.outcome());
        assertNull(s.report(), "fim normal não é erro nem aviso");
    }

    @Test
    void reuniaoQueAcabouAntesDeEntrarFalha() {
        m.on(Signal.IN_LOBBY, at(5));
        assertEquals(Outcome.FAILED, m.on(Signal.MEETING_ENDED, at(30)).outcome());
    }

    @Test
    void tempoMaximoEncerraEGuardaOAudio() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.tick(at(7199), 5).changed());
        assertEquals(Outcome.UPLOAD, m.tick(at(7200), 5).outcome());
    }

    @Test
    void comandoDeSairApagaTudoEmQualquerFase() {
        m.on(Signal.ADMITTED, at(0));
        Step s = m.on(Signal.OPT_OUT_COMMAND, at(100));
        assertEquals(Outcome.OPT_OUT, s.outcome());

        SessionMachine lobby = new SessionMachine(T0, Duration.ofHours(1), Duration.ofMinutes(10), Duration.ofSeconds(60));
        lobby.on(Signal.IN_LOBBY, at(1));
        assertEquals(Outcome.OPT_OUT, lobby.on(Signal.OPT_OUT_COMMAND, at(2)).outcome());
    }

    @Test
    void pessoaTirouORoboDescartaOAudio() {
        m.on(Signal.ADMITTED, at(0));
        Step s = m.on(Signal.STOP_REQUESTED, at(100));
        assertEquals(Outcome.DISCARD, s.outcome());
    }

    @Test
    void erroGravandoAindaSobeOQueTem() {
        m.on(Signal.ADMITTED, at(0));
        Step s = m.on(Signal.ERROR, at(100));
        assertEquals(Outcome.UPLOAD, s.outcome());
        assertEquals("ERRO", s.report());
    }

    @Test
    void erroAntesDeGravarFalha() {
        Step s = m.on(Signal.ERROR, at(2));
        assertEquals(Outcome.FAILED, s.outcome());
        assertEquals("ERRO", s.report());
    }

    @Test
    void depoisDeTerminarNadaMaisAcontece() {
        m.on(Signal.OPT_OUT_COMMAND, at(1));
        assertFalse(m.on(Signal.ADMITTED, at(2)).changed());
        assertFalse(m.on(Signal.ERROR, at(3)).changed());
        assertFalse(m.tick(at(99999), 0).changed());
    }

    @Test
    void admitidoDeNovoNaoReiniciaAGravacao() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.on(Signal.ADMITTED, at(5)).changed());
        assertFalse(m.on(Signal.IN_LOBBY, at(6)).changed());
    }

    @Test
    void gravadorQueFalhaDuranteAGravacaoEncerraComErroEEnviaOQueTiver() {
        m.on(Signal.ADMITTED, at(0));
        Step step = m.on(Signal.RECORDER_FAILED, at(30));
        assertEquals(Phase.FINISHED, step.phase());
        assertEquals("ERRO", step.report());
        assertEquals(SessionMachine.RECORDER_FAILED_DETAIL, step.detail());
        assertEquals(Outcome.UPLOAD, step.outcome());
    }

    @Test
    void gravadorSoImportaDuranteAGravacao() {
        assertFalse(m.on(Signal.RECORDER_FAILED, at(1)).changed());
        assertEquals(Phase.JOINING, m.phase());
    }

    @Test
    void motivoDeEntradaEncerraComErroEOTextoDoQueFazer() {
        Step link = m.on(Signal.INVALID_LINK, at(5));
        assertEquals("ERRO", link.report());
        assertEquals(SessionMachine.INVALID_LINK_DETAIL, link.detail());
        assertEquals(Outcome.FAILED, link.outcome());

        SessionMachine outra = new SessionMachine(T0, Duration.ofHours(2), Duration.ofMinutes(10), Duration.ofSeconds(120));
        assertEquals(SessionMachine.SIGN_IN_REQUIRED_DETAIL, outra.on(Signal.SIGN_IN_REQUIRED, at(5)).detail());

        SessionMachine semLogin = new SessionMachine(T0, Duration.ofHours(2), Duration.ofMinutes(10), Duration.ofSeconds(120));
        Step conta = semLogin.on(Signal.ACCOUNT_SIGNED_OUT, at(5));
        assertEquals("ERRO", conta.report());
        assertEquals(SessionMachine.ACCOUNT_SIGNED_OUT_DETAIL, conta.detail());
        assertEquals(Outcome.FAILED, conta.outcome());
    }

    @Test
    void motivoDeEntradaNaoValeDepoisDeAdmitido() {
        m.on(Signal.ADMITTED, at(0));
        assertFalse(m.on(Signal.INVALID_LINK, at(5)).changed());
        assertFalse(m.on(Signal.SIGN_IN_REQUIRED, at(5)).changed());
        assertEquals(Phase.RECORDING, m.phase());
    }

    @Test
    void desligamentoGravandoEnviaOQueTiver() {
        m.on(Signal.ADMITTED, at(0));
        Step step = m.on(Signal.SHUTDOWN, at(30));
        assertEquals("ERRO", step.report());
        assertEquals(SessionMachine.SHUTDOWN_RECORDING_DETAIL, step.detail());
        assertEquals(Outcome.UPLOAD, step.outcome());
    }

    @Test
    void desligamentoAntesDeGravarSoSai() {
        m.on(Signal.IN_LOBBY, at(5));
        Step step = m.on(Signal.SHUTDOWN, at(30));
        assertEquals("ERRO", step.report());
        assertEquals(SessionMachine.SHUTDOWN_BEFORE_DETAIL, step.detail());
        assertEquals(Outcome.FAILED, step.outcome());
    }

    @Test
    void navegadorQueCaiGravandoEncerraNaHoraEEnviaOQueTiver() {
        m.on(Signal.ADMITTED, at(0));
        Step step = m.on(Signal.BROWSER_GONE, at(600));
        assertEquals("ERRO", step.report());
        assertEquals(SessionMachine.BROWSER_GONE_RECORDING_DETAIL, step.detail());
        assertEquals(Outcome.UPLOAD, step.outcome(), "sem esperar os 2 minutos de fora da chamada");
    }

    @Test
    void navegadorQueCaiAntesDeGravarFalhaNaHora() {
        m.on(Signal.IN_LOBBY, at(5));
        Step step = m.on(Signal.BROWSER_GONE, at(30));
        assertEquals("ERRO", step.report());
        assertEquals(SessionMachine.BROWSER_GONE_BEFORE_DETAIL, step.detail());
        assertEquals(Outcome.FAILED, step.outcome(), "sem esperar o tempo de admissão");
    }

    @Test
    void registraARegraDeSaidaSozinho() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(10), 2);
        m.tick(at(100), 0);
        assertNull(m.exitRule(), "ainda não terminou");
        m.tick(at(220), 0);
        assertEquals("ficou sozinho na chamada por 120 s", m.exitRule());
    }

    @Test
    void registraARegraDeSaidaContagemIlegivel() {
        m.on(Signal.ADMITTED, at(0));
        m.tick(at(10), 2);
        m.tick(at(100), -1);
        m.tick(at(280), -1);
        m.tick(at(400), -1);
        assertEquals("não deu para contar as pessoas por 3 min (contei como sala vazia) e mais 120 s", m.exitRule());
    }

    @Test
    void registraARegraDeSaidaForaDaChamadaETempoMaximoESinal() {
        m.on(Signal.ADMITTED, at(0));
        m.on(Signal.OUT_OF_CALL, at(100));
        m.on(Signal.OUT_OF_CALL, at(220));
        assertEquals("a tela ficou fora da chamada, sem estado reconhecido, por 120 s", m.exitRule());

        SessionMachine max = new SessionMachine(T0, Duration.ofHours(2), Duration.ofMinutes(10), Duration.ofSeconds(120));
        max.on(Signal.ADMITTED, at(0));
        max.tick(at(7200), 5);
        assertEquals("tempo máximo de gravação (120 min)", max.exitRule());

        SessionMachine ended = new SessionMachine(T0, Duration.ofHours(2), Duration.ofMinutes(10), Duration.ofSeconds(120));
        ended.on(Signal.ADMITTED, at(0));
        ended.on(Signal.MEETING_ENDED, at(60));
        assertEquals("sinal MEETING_ENDED", ended.exitRule());

        SessionMachine lobby = new SessionMachine(T0, Duration.ofHours(2), Duration.ofMinutes(10), Duration.ofSeconds(120));
        lobby.on(Signal.IN_LOBBY, at(5));
        lobby.tick(at(600), -1);
        assertEquals("ninguém admitiu em 600 s", lobby.exitRule());
    }
}
