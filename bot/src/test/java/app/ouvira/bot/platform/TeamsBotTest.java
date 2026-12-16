package app.ouvira.bot.platform;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.platform.TeamsBot.Sel;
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
    String textoDaSalaDeEspera() {
        return "Someone in the meeting should let you in soon";
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Someone in the meeting should let you in soon          | LOBBY
            We've let people in the meeting know you're waiting. They'll let you in soon | LOBBY
            Waiting for someone to let you in                       | LOBBY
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
}
