package app.ouvira.bot.platform;

import com.microsoft.playwright.Page;
import java.util.List;

/**
 * Zoom: NÃO implementado (decisão do plano de paridade, Zoom por último).
 *
 * <p>Desde 2026 o Zoom exige, para um robô de terceiros entrar numa reunião, um token OBF (On Behalf Of) obtido
 * por um app aprovado na revisão do Zoom Marketplace, com a pessoa dona da reunião autorizando o app. Sem isso,
 * o convidado "robô" é barrado. Enquanto isso, a API não agenda Zoom ({@code MeetingPlatform.ZOOM.supported() ==
 * false}) e o usuário é orientado a usar a extensão do Chrome. Quando for implementado: Meeting SDK para Linux ou
 * entrada web com o token OBF, mantendo esta interface.
 */
public class ZoomBot implements MeetingBot {

    private static UnsupportedOperationException unsupported() {
        return new UnsupportedOperationException("O robô do Ouvira ainda não entra em reuniões do Zoom (precisa de token OBF e revisão do app).");
    }

    @Override public void join(Page page, String url, String botName) { throw unsupported(); }
    @Override public PageState state(Page page) { throw unsupported(); }
    @Override public int othersCount(Page page) { throw unsupported(); }
    @Override public void sendChat(Page page, String text) { throw unsupported(); }
    @Override public List<String> newChatMessages(Page page) { throw unsupported(); }
    @Override public void leave(Page page) { throw unsupported(); }
}
