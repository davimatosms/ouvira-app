package app.ouvira.bot.platform;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Microsoft Teams (versão web) como convidado anônimo. TODOS os seletores do Teams ficam nesta classe (bloco
 * {@link Sel}). Escrito sem acesso a uma reunião real: valide com uma reunião de teste e ajuste o que falhar
 * (ver docs/arquitetura-integracoes.md, "Como validar o robô"). O organizador precisa permitir convidados
 * anônimos; se a empresa bloquear, o robô cai em "não admitido".
 */
public class TeamsBot implements MeetingBot {

    /** Seletores e textos do Teams web (en-US). */
    static final class Sel {
        static final String CONTINUE_IN_BROWSER = "button:has-text('Continue on this browser'), [data-tid='joinOnWeb']";
        static final String NAME_INPUT = "input[data-tid='prejoin-display-name-input'], input[placeholder*='name' i]";
        static final String MIC_OFF = "[data-tid='toggle-mute'][aria-checked='true'], [data-tid='toggle-mute'][aria-pressed='true']";
        static final String CAM_OFF = "[data-tid='toggle-video'][aria-checked='true'], [data-tid='toggle-video'][aria-pressed='true']";
        static final String[] JOIN = {"button[data-tid='prejoin-join-button']", "button:has-text('Join now')"};
        static final String HANGUP = "button#hangup-button, [data-tid='hangup-button']";
        static final String ROSTER = "button#roster-button, [data-tid='roster-button']";
        static final String CHAT_BUTTON = "button#chat-button, [data-tid='chat-button']";
        /**
         * Cada pessoa do grupo "In this meeting" do painel de participantes (aberto pelo botão {@link #ROSTER}). Só
         * esse grupo: a mesma árvore lista também "Others invited" e a sala de espera, e quem só foi convidado não
         * pode receber a transcrição (#333).
         */
        static final String PEOPLE_ITEMS = "[role='treeitem'][data-tid^='participantsInCall-']";
        /** Cabeçalhos de grupo do painel, caso algum venha junto com as pessoas: nunca são nomes. */
        static final Pattern GROUP_HEADER = Pattern.compile("^(In this meeting|In the meeting|Others invited|Invited|Waiting in lobby|In the lobby|Lobby|Na reunião|Nesta reunião|Outros convidados|Convidados|Aguardando no lobby|No lobby)$", Pattern.CASE_INSENSITIVE);
        static final String CHAT_INPUT = "[data-tid='ckeditor'] [contenteditable='true'], div[role='textbox'][aria-label*='message' i]";
        static final String CHAT_SEND = "button[data-tid='newMessageCommands-send'], button[aria-label*='Send' i]";
        static final String CHAT_MESSAGES = "[data-tid='chat-pane-message'], [data-tid='message-body']";
        static final Pattern LOBBY = Pattern.compile("let you in soon|Someone in the meeting should let you in|waiting for (someone|the host|the organizer)|know you['’]re waiting|When the meeting starts", Pattern.CASE_INSENSITIVE);
        static final Pattern DENIED = Pattern.compile("denied your request|declined|can't join this meeting|not allowed to join", Pattern.CASE_INSENSITIVE);
        static final Pattern REMOVED = Pattern.compile("removed from the meeting|removed you from the (meeting|call)|You've been removed", Pattern.CASE_INSENSITIVE);
        /** Na falha de entrada: link que não leva a uma reunião. */
        static final Pattern INVALID_LINK = Pattern.compile("meeting link is (invalid|not valid)|meeting (link )?has expired|(couldn't|can't|could not) find (the|this) meeting|meeting (doesn't|does not) exist", Pattern.CASE_INSENSITIVE);
        /** Na falha de entrada: reunião que só aceita quem tem login (convidado anônimo barrado). */
        static final Pattern SIGN_IN_REQUIRED = Pattern.compile("Sign in to join|need to sign in|anonymous (users|participants|guests) (can't|cannot|aren't allowed|are not allowed)|organization (doesn't|does not) allow", Pattern.CASE_INSENSITIVE);
        static final Pattern ENDED = Pattern.compile("meeting has ended|meeting ended|You left the meeting", Pattern.CASE_INSENSITIVE);

        private Sel() {}
    }

    private int seenMessages;

    @Override
    public void join(Page page, String url, String botName) {
        page.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(60_000));
        Dom.clickAny(page, 20_000, Sel.CONTINUE_IN_BROWSER);   // evita abrir o aplicativo do Teams
        Dom.waitAny(page, 45_000, "campo de nome do Teams", Sel.NAME_INPUT).fill(botName);
        Dom.clickAny(page, 1500, Sel.MIC_OFF);
        Dom.clickAny(page, 1500, Sel.CAM_OFF);
        if (!Dom.clickAny(page, 15_000, Sel.JOIN)) throw new IllegalStateException("Não encontrei na tela: botão de entrar do Teams");
    }

    @Override
    public PageState state(Page page) {
        if (Dom.visible(page, Sel.HANGUP)) return PageState.IN_CALL;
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
                    }""", Sel.ROSTER);
            int total = ((Number) n).intValue();
            return total < 0 ? -1 : Math.max(0, total - 1);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    @Override
    public List<String> participantNames(Page page, String botName) {
        try {
            if (!Dom.visible(page, Sel.PEOPLE_ITEMS)) Dom.clickAny(page, 2000, Sel.ROSTER);
            Dom.waitAny(page, 3000, "lista de participantes do Teams", Sel.PEOPLE_ITEMS);
            return Participants.names(page.locator(Sel.PEOPLE_ITEMS).allInnerTexts(), botName).stream()
                    .filter(name -> !Sel.GROUP_HEADER.matcher(name).matches())
                    .toList();
        } catch (RuntimeException e) {
            return List.of();
        } finally {
            try {
                openChat(page);   // volta para o chat, onde chega o /sair-ouvira
            } catch (RuntimeException ignored) {
                // a próxima leitura do chat tenta abrir de novo
            }
        }
    }

    @Override
    public void sendChat(Page page, String text) {
        openChat(page);
        var input = Dom.waitAny(page, 10_000, "campo do chat do Teams", Sel.CHAT_INPUT);
        input.click();
        input.fill(text);
        if (!Dom.clickAny(page, 2000, Sel.CHAT_SEND)) input.press("Enter");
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
        Dom.clickAny(page, 2000, Sel.HANGUP);
    }

    private void openChat(Page page) {
        if (!Dom.visible(page, Sel.CHAT_INPUT)) Dom.clickAny(page, 3000, Sel.CHAT_BUTTON);
    }
}
