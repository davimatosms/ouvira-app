package app.ouvira.bot.platform;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.platform.TeamsBot.Sel;
import app.ouvira.bot.platform.MeetingBot.JoinProblem;
import app.ouvira.bot.platform.MeetingBot.PageState;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Como o robô lê a tela do Microsoft Teams, com uma página falsa (sem navegador e sem reunião real). */
class TeamsBotTest extends LeituraDaTelaTest {

    TeamsBotTest() {
        super(new TeamsBot(), Sel.HANGUP, Sel.ROSTER, Sel.CHAT_INPUT, Sel.CHAT_BUTTON, Sel.CHAT_MESSAGES);
    }

    @Override
    String itensDePessoas() {
        return Sel.PEOPLE_ITEMS;
    }

    @Test
    void soQuemEstaNaReuniaoVoltaNemConvidadosNemCabecalhos() {
        // a árvore inteira do painel, como o Teams mostra numa reunião agendada
        fake.visible.add("[role='tree'] [role='treeitem']");
        fake.innerTexts.put("[role='tree'] [role='treeitem']",
                List.of("In this meeting (2)", "Ana Souza", "Bruno", "Others invited (2)", "Carla", "Davi"));
        // só os itens do grupo de quem está na reunião
        fake.visible.add(Sel.PEOPLE_ITEMS);
        fake.visible.add(Sel.CHAT_INPUT);
        fake.innerTexts.put(Sel.PEOPLE_ITEMS, List.of("In this meeting (2)", "Ana Souza\nOrganizer", "Bruno (Guest)"));

        assertEquals(List.of("Ana Souza", "Bruno"), new TeamsBot().participantNames(fake.page, "Ouvira Notetaker"),
                "quem só foi convidado não pode receber a transcrição");
    }

    @Override
    String textoDaSalaDeEspera() {
        return "Someone in the meeting should let you in soon";
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Someone in the meeting should let you in soon          | LOBBY
            We've let people in the meeting know you're waiting. They'll let you in soon | LOBBY
            Waiting for someone to let you in                       | LOBBY
            "When the meeting starts, we'll let people know you're waiting." | LOBBY
            We’ll let people know you’re waiting                    | LOBBY
            Waiting for the organizer to start the meeting          | LOBBY
            Sorry, but you were denied your request to join         | DENIED
            Your request to join was declined                       | DENIED
            You're not allowed to join this meeting                 | DENIED
            You've been removed from this meeting                   | REMOVED
            Someone removed you from the meeting                    | REMOVED
            Ana Souza removed you from the call                     | REMOVED
            Ana Souza removed Bruno from the meeting                | UNKNOWN
            The meeting has ended                                   | ENDED
            Meeting ended                                           | ENDED
            You left the meeting                                    | ENDED
            Connecting...                                           | UNKNOWN
            """)
    void leOEstadoPeloTextoDaTela(String texto, PageState esperado) {
        fake.texts.add(texto);
        assertEquals(esperado, new TeamsBot().state(fake.page));
    }

    @Test
    void removidoValeMaisQueONaoPodeEntrarQueApareceJunto() {
        fake.texts.addAll(List.of("You've been removed from the meeting", "You can't join this meeting"));
        assertEquals(PageState.REMOVED, new TeamsBot().state(fake.page));
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            This meeting link is invalid                            | INVALID_LINK
            This meeting has expired                                | INVALID_LINK
            We couldn't find the meeting                            | INVALID_LINK
            Sign in to join this meeting                            | SIGN_IN_REQUIRED
            Anonymous users can't join this meeting                 | SIGN_IN_REQUIRED
            Your organization doesn't allow you to join             | SIGN_IN_REQUIRED
            Someone in the meeting should let you in soon          | UNKNOWN
            Choose your audio and video settings                    | UNKNOWN
            """)
    void leOMotivoDaFalhaDeEntrada(String texto, JoinProblem esperado) {
        fake.texts.add(texto);
        assertEquals(esperado, new TeamsBot().joinProblem(fake.page));
    }
}
