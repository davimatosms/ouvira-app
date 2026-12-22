package app.ouvira.bot.platform;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.platform.GoogleMeetBot.Sel;
import app.ouvira.bot.platform.MeetingBot.JoinProblem;
import app.ouvira.bot.platform.MeetingBot.PageState;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Como o robô lê a tela do Google Meet, com uma página falsa (sem navegador e sem reunião real). */
class GoogleMeetBotTest extends LeituraDaTelaTest {

    GoogleMeetBotTest() {
        super(new GoogleMeetBot(), Sel.LEAVE, Sel.PEOPLE, Sel.CHAT_INPUT, Sel.CHAT_BUTTON, Sel.CHAT_MESSAGES);
    }

    @Override
    String itensDePessoas() {
        return Sel.PEOPLE_ITEMS;
    }

    @Override
    String textoDaSalaDeEspera() {
        return "Asking to be let in…";
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Asking to be let in…                                    | LOBBY
            Someone will let you in soon                            | LOBBY
            Waiting for the host to join                            | LOBBY
            Please wait until a meeting host brings you into the call | LOBBY
            You'll be able to join in just a moment                 | LOBBY
            Someone in the call denied your request to join         | DENIED
            You can't join this video call                          | DENIED
            You've been removed from the meeting                    | REMOVED
            You were removed from the call                          | REMOVED
            Someone removed you from the meeting                    | REMOVED
            Ana Souza removed you from the call                     | REMOVED
            Ana Souza removed Bruno from the meeting                | UNKNOWN
            The meeting has ended                                   | ENDED
            You left the meeting                                    | ENDED
            Return to home screen                                   | ENDED
            Getting ready...                                        | UNKNOWN
            """)
    void leOEstadoPeloTextoDaTela(String texto, PageState esperado) {
        fake.texts.add(texto);
        assertEquals(esperado, new GoogleMeetBot().state(fake.page));
    }

    @Test
    void salaDeEsperaComBotaoDeSairNaoEChamada() {
        fake.visible.add(Sel.LEAVE);
        fake.visible.add(Sel.CHAT_BUTTON);
        fake.texts.add("Please wait until a meeting host brings you into the call");
        assertEquals(PageState.LOBBY, new GoogleMeetBot().state(fake.page));

        fake.texts.clear();   // o anfitrião admitiu: a frase some e os botões ficam
        assertEquals(PageState.IN_CALL, new GoogleMeetBot().state(fake.page));
    }

    @Test
    void mensagemNoChatParecidaComASalaDeEsperaNaoTiraORoboDaChamada() {
        fake.visible.add(Sel.LEAVE);
        fake.texts.add("Waiting for the host to join, someone will let you in soon");
        assertEquals(PageState.IN_CALL, new GoogleMeetBot().state(fake.page));
    }

    @Test
    void convidadoSemContaDigitaONomeAntesDeEntrar() {
        fake.visible.add(Sel.NAME_INPUT);
        fake.visible.add(Sel.JOIN[0]);
        new GoogleMeetBot().join(fake.page, "https://meet.google.com/abc-defg-hij", "Ouvira Notetaker");
        assertEquals("Ouvira Notetaker", fake.filled.get(Sel.NAME_INPUT));
        assertTrue(fake.clicked.contains(Sel.JOIN[0]));
    }

    @Test
    void logadoNaContaDoRoboEntraSemCampoDeNome() {
        fake.visible.add(Sel.JOIN[0]);   // com conta, o Meet não mostra o campo de nome (#405)
        new GoogleMeetBot().join(fake.page, "https://meet.google.com/abc-defg-hij", "Ouvira Notetaker");
        assertTrue(fake.filled.isEmpty());
        assertTrue(fake.clicked.contains(Sel.JOIN[0]));
    }

    @Test
    void removidoValeMaisQueONaoPodeEntrarQueApareceJunto() {
        fake.texts.addAll(List.of("You've been removed from the meeting", "You can't join this call"));
        assertEquals(PageState.REMOVED, new GoogleMeetBot().state(fake.page));
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Check your meeting code                                 | INVALID_LINK
            Invalid video call name.                                | INVALID_LINK
            This meeting link has expired                           | INVALID_LINK
            Sign in to join this call                               | SIGN_IN_REQUIRED
            You can't join this video call                          | SIGN_IN_REQUIRED
            Only people in acme.com can join this call              | SIGN_IN_REQUIRED
            Asking to be let in…                                    | UNKNOWN
            Ready to join?                                          | UNKNOWN
            """)
    void leOMotivoDaFalhaDeEntrada(String texto, JoinProblem esperado) {
        fake.texts.add(texto);
        assertEquals(esperado, new GoogleMeetBot().joinProblem(fake.page));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "https://meet.google.com/abc-defg-hij|https://meet.google.com/abc-defg-hij?hl=en",
            "https://meet.google.com/abc-defg-hij?authuser=0|https://meet.google.com/abc-defg-hij?authuser=0&hl=en",
            "https://meet.google.com/abc-defg-hij?hl=pt-BR|https://meet.google.com/abc-defg-hij?hl=en",
            "https://meet.google.com/abc-defg-hij?hl=pt-BR&authuser=1|https://meet.google.com/abc-defg-hij?authuser=1&hl=en",
            "https://meet.google.com/abc-defg-hij?pli=1#x|https://meet.google.com/abc-defg-hij?pli=1&hl=en#x"
    })
    void abreOMeetEmInglesMesmoLogadoNumaContaEmPortugues(String url, String esperado) {
        assertEquals(esperado, GoogleMeetBot.englishUi(url));
    }

    @Test
    void botaoDeEntrarEmPortuguesServeDeReserva() {
        assertTrue(List.of(Sel.JOIN).contains("button:has-text('Pedir para participar')"));
        assertTrue(List.of(Sel.JOIN).contains("button:has-text('Participar agora')"));
        assertTrue(Sel.NAME_INPUT.contains("Seu nome"));
    }

    @Test
    void semNumeroNoBotaoOAvisoDeSalaVaziaContaComoNinguem() {
        GoogleMeetBot bot = new GoogleMeetBot();
        assertEquals(-1, bot.othersCount(fake.page), "sem número e sem aviso: não dá para saber");
        fake.texts.add("You're the only one here");
        assertEquals(0, bot.othersCount(fake.page));
        fake.texts.clear();
        fake.texts.add("Você é a única pessoa aqui");
        assertEquals(0, bot.othersCount(fake.page));
    }

    @Test
    void numeroLidoVenceOAvisoDeSalaVazia() {
        GoogleMeetBot bot = new GoogleMeetBot();
        fake.texts.add("You're the only one here");
        fake.evaluateResults.put(GoogleMeetBot.Sel.PEOPLE, 3);
        assertEquals(2, bot.othersCount(fake.page));
    }

    @Test
    void trechosDeFalaDaPaginaViramSpeakerTurn() {
        List<SpeakerTurn> turns = GoogleMeetBot.parseTurns(List.of(
                List.of("Ana Souza", "1700000000000", "1700000004000"),
                List.of("quebrado", "x", "1"),
                List.of("curto"),
                "lixo"));
        assertEquals(List.of(new SpeakerTurn("Ana Souza", 1_700_000_000_000L, 1_700_000_004_000L)), turns);
        assertEquals(List.of(), GoogleMeetBot.parseTurns(null));
    }

    @Test
    void observadorLeLegendasEBlocosDeVideoSemDuplicarInstalacao() {
        assertTrue(GoogleMeetBot.WATCH_SCRIPT.contains("if (window.__ouvSpk) return true"));
        assertTrue(GoogleMeetBot.WATCH_SCRIPT.contains("data-participant-id"));
        assertTrue(GoogleMeetBot.WATCH_SCRIPT.contains("aria-label*=\"aption\" i"));
        assertTrue(Sel.CAPTIONS_ON.contains("Turn on captions"));
    }
}
