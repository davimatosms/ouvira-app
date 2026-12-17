package app.ouvira.bot.platform;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Google Meet como convidado. TODOS os seletores do Meet ficam nesta classe (bloco {@link Sel}). A interface do
 * Meet muda sem aviso e este arquivo foi escrito sem acesso a uma reunião real: antes de confiar, rode uma
 * reunião de teste (ver docs/arquitetura-integracoes.md, "Como validar o robô") e ajuste o que falhar; os
 * screenshots de falha ficam em BOT_DEBUG_DIR. O navegador abre em inglês (en-US) para os textos serem estáveis.
 */
public class GoogleMeetBot implements MeetingBot {

    /** Seletores e textos do Meet (en-US). */
    static final class Sel {
        static final String NAME_INPUT = "input[aria-label*='Your name' i], input[placeholder*='Your name' i]";
        static final String NO_MEDIA = "button:has-text('Continue without microphone and camera')";
        static final String MIC_OFF = "[role=button][aria-label*='Turn off microphone' i], button[aria-label*='Turn off microphone' i]";
        static final String CAM_OFF = "[role=button][aria-label*='Turn off camera' i], button[aria-label*='Turn off camera' i]";
        static final String[] JOIN = {"button:has-text('Ask to join')", "button:has-text('Join now')", "button:has-text('Join')"};
        static final String DISMISS = "button:has-text('Got it'), button:has-text('Dismiss')";
        static final String LEAVE = "button[aria-label*='Leave call' i]";
        static final String PEOPLE = "button[aria-label*='Show everyone' i], button[aria-label*='People' i]";
        static final String CHAT_BUTTON = "button[aria-label*='Chat with everyone' i]";
        /** Cada pessoa no painel de pessoas (aberto pelo botão {@link #PEOPLE}). */
        static final String PEOPLE_ITEMS = "[role='list'][aria-label*='Participants' i] [role='listitem']";
        static final String CHAT_INPUT = "textarea[aria-label*='Send a message' i]";
        static final String CHAT_MESSAGES = "[data-message-text], div[jsname='dTKtvb']";
        static final Pattern LOBBY = Pattern.compile("Asking to be let in|Someone will let you in|Waiting for the host|let you in soon|brings you into the call|be able to join in just a moment", Pattern.CASE_INSENSITIVE);
        static final Pattern DENIED = Pattern.compile("denied your request|You can't join this (video )?call|can't join", Pattern.CASE_INSENSITIVE);
        static final Pattern REMOVED = Pattern.compile("removed (you )?from the (meeting|call)", Pattern.CASE_INSENSITIVE);
        /** Na falha de entrada: link que não leva a uma reunião. */
        static final Pattern INVALID_LINK = Pattern.compile("Check your meeting code|Invalid video call name|meeting code (is )?(invalid|not valid)|(video call|meeting) (link )?(is invalid|has expired|isn't valid)", Pattern.CASE_INSENSITIVE);
        /** Na falha de entrada: reunião que só aceita quem tem login (convidado anônimo barrado). */
        static final Pattern SIGN_IN_REQUIRED = Pattern.compile("Sign in to join|sign in with your Google account|You can't join this video call|Only (people|users) (in|from) .+ can join", Pattern.CASE_INSENSITIVE);
        static final Pattern ENDED = Pattern.compile("meeting has ended|You left the meeting|call has ended|Return to home screen", Pattern.CASE_INSENSITIVE);

        private Sel() {}
    }

    private int seenMessages;

    @Override
    public void join(Page page, String url, String botName) {
        page.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(60_000));
        Dom.clickAny(page, 3000, Sel.DISMISS);
        Dom.clickAny(page, 4000, Sel.NO_MEDIA);   // "continuar sem microfone e câmera", quando o Meet pergunta
        // Convidado sem conta digita o nome; logado na conta do robô (#405) o Meet já mostra o botão de entrar.
        Dom.waitAny(page, 30_000, "campo de nome ou botão de entrar do Meet", joinScreen());
        if (Dom.visible(page, Sel.NAME_INPUT)) page.locator(Sel.NAME_INPUT).first().fill(botName);
        Dom.clickAny(page, 1500, Sel.MIC_OFF);
        Dom.clickAny(page, 1500, Sel.CAM_OFF);
        if (!Dom.clickAny(page, 15_000, Sel.JOIN)) throw new IllegalStateException("Não encontrei na tela: botão de entrar do Meet");
    }

    /** O que aparece na tela de entrada: o campo de nome (sem conta) ou o botão de entrar (com conta). */
    static String[] joinScreen() {
        String[] all = new String[Sel.JOIN.length + 1];
        all[0] = Sel.NAME_INPUT;
        System.arraycopy(Sel.JOIN, 0, all, 1, Sel.JOIN.length);
        return all;
    }

    @Override
    public PageState state(Page page) {
        if (Dom.visible(page, Sel.LEAVE)) return PageState.IN_CALL;
        if (Dom.textVisible(page, Sel.REMOVED)) return PageState.REMOVED;
        if (Dom.textVisible(page, Sel.DENIED)) return PageState.DENIED;
        if (Dom.textVisible(page, Sel.LOBBY)) return PageState.LOBBY;
        if (Dom.textVisible(page, Sel.ENDED)) return PageState.ENDED;
        return Dom.gone(page) ? PageState.GONE : PageState.UNKNOWN;
    }

    @Override
    public JoinProblem joinProblem(Page page) {
        if (Dom.textVisible(page, Sel.INVALID_LINK)) return JoinProblem.INVALID_LINK;
        if (Dom.textVisible(page, Sel.SIGN_IN_REQUIRED)) return JoinProblem.SIGN_IN_REQUIRED;
        return JoinProblem.UNKNOWN;
    }

    @Override
    public int othersCount(Page page) {
        try {
            Object n = page.evaluate("""
                    (sel) => {
                      const b = document.querySelector(sel);
                      if (!b) return -1;
                      const m = (b.innerText || b.getAttribute('aria-label') || '').match(/\\d+/);
                      return m ? parseInt(m[0], 10) : -1;
                    }""", Sel.PEOPLE);
            int total = ((Number) n).intValue();
            return total < 0 ? -1 : Math.max(0, total - 1);   // tira o próprio robô
        } catch (RuntimeException e) {
            return -1;
        }
    }

    @Override
    public List<String> participantNames(Page page, String botName) {
        try {
            if (!Dom.visible(page, Sel.PEOPLE_ITEMS)) Dom.clickAny(page, 2000, Sel.PEOPLE);
            Dom.waitAny(page, 3000, "lista de pessoas do Meet", Sel.PEOPLE_ITEMS);
            return Participants.names(page.locator(Sel.PEOPLE_ITEMS).allInnerTexts(), botName);
        } catch (RuntimeException e) {
            return List.of();
        } finally {
            try {
                openChat(page);   // o Meet mostra um painel por vez: volta para o chat, onde chega o /sair-ouvira
            } catch (RuntimeException ignored) {
                // a próxima leitura do chat tenta abrir de novo
            }
        }
    }

    @Override
    public void sendChat(Page page, String text) {
        openChat(page);
        var input = Dom.waitAny(page, 10_000, "campo do chat do Meet", Sel.CHAT_INPUT);
        input.fill(text);
        input.press("Enter");
    }

    @Override
    public List<String> newChatMessages(Page page) {
        try {
            if (!Dom.visible(page, Sel.CHAT_INPUT)) openChat(page);
            List<String> all = page.locator(Sel.CHAT_MESSAGES).allInnerTexts();
            List<String> fresh = all.size() > seenMessages ? all.subList(seenMessages, all.size()) : List.of();
            seenMessages = all.size();
            return List.copyOf(fresh);
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    @Override
    public void leave(Page page) {
        Dom.clickAny(page, 2000, Sel.LEAVE);
    }

    private void openChat(Page page) {
        if (!Dom.visible(page, Sel.CHAT_INPUT)) Dom.clickAny(page, 3000, Sel.CHAT_BUTTON);
    }
}
