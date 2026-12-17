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

    /** Seletores e textos do Meet (en-US; os em português servem de reserva se o {@code hl=en} não valer). */
    static final class Sel {
        static final String NAME_INPUT = "input[aria-label*='Your name' i], input[placeholder*='Your name' i], "
                + "input[aria-label*='Seu nome' i], input[placeholder*='Seu nome' i]";
        static final String NO_MEDIA = "button:has-text('Continue without microphone and camera'), "
                + "button:has-text('Continuar sem microfone e câmera')";
        static final String MIC_OFF = "[role=button][aria-label*='Turn off microphone' i], button[aria-label*='Turn off microphone' i], "
                + "[role=button][aria-label*='Desativar microfone' i], button[aria-label*='Desativar microfone' i]";
        static final String CAM_OFF = "[role=button][aria-label*='Turn off camera' i], button[aria-label*='Turn off camera' i], "
                + "[role=button][aria-label*='Desativar câmera' i], button[aria-label*='Desativar câmera' i]";
        /** Em inglês e, de reserva, em português: a conta do robô pode abrir o Meet na língua dela mesmo com hl=en. */
        static final String[] JOIN = {"button:has-text('Ask to join')", "button:has-text('Join now')", "button:has-text('Join')",
                "button:has-text('Pedir para participar')", "button:has-text('Participar agora')", "button:has-text('Participar')"};
        static final String DISMISS = "button:has-text('Got it'), button:has-text('Dismiss'), button:has-text('Entendi'), "
                + "button:has-text('Dispensar')";
        /** Balão "Microphone not found" / "Microfone não encontrado" na prévia: a máquina do robô não tem microfone. */
        static final String CLOSE_POPUP = "[role=dialog] button[aria-label='Close' i], [role=dialog] button[aria-label='Fechar' i], "
                + "button[aria-label='Close' i], button[aria-label='Fechar' i]";
        static final String LEAVE = "button[aria-label*='Leave call' i], button[aria-label*='Sair da chamada' i]";
        static final String PEOPLE = "button[aria-label*='Show everyone' i], button[aria-label*='People' i], "
                + "button[aria-label*='Mostrar todos' i], button[aria-label*='Pessoas' i]";
        static final String CHAT_BUTTON = "button[aria-label*='Chat with everyone' i], button[aria-label*='Chat com todos' i]";
        /** Cada pessoa no painel de pessoas (aberto pelo botão {@link #PEOPLE}). */
        static final String PEOPLE_ITEMS = "[role='list'][aria-label*='Participants' i] [role='listitem'], "
                + "[role='list'][aria-label*='Participantes' i] [role='listitem']";
        static final String CHAT_INPUT = "textarea[aria-label*='Send a message' i], textarea[aria-label*='Enviar uma mensagem' i], "
                + "textarea[aria-label*='Enviar mensagem' i]";
        static final String CHAT_MESSAGES = "[data-message-text], div[jsname='dTKtvb']";
        static final Pattern LOBBY = Pattern.compile("Asking to be let in|Someone will let you in|Waiting for the host|let you in soon|brings you into the call|be able to join in just a moment"
                + "|Pedindo para participar|Pedindo para entrar|Alguém vai deixar você entrar|vai permitir sua entrada|Aguardando o organizador", Pattern.CASE_INSENSITIVE);
        static final Pattern DENIED = Pattern.compile("denied your request|You can't join this (video )?call|can't join|recusou (o )?seu pedido|Não é possível participar", Pattern.CASE_INSENSITIVE);
        static final Pattern REMOVED = Pattern.compile("removed (you )?from the (meeting|call)|removeu você d[ao] (reunião|chamada)", Pattern.CASE_INSENSITIVE);
        /** Na falha de entrada: link que não leva a uma reunião. */
        static final Pattern INVALID_LINK = Pattern.compile("Check your meeting code|Invalid video call name|meeting code (is )?(invalid|not valid)|(video call|meeting) (link )?(is invalid|has expired|isn't valid)", Pattern.CASE_INSENSITIVE);
        /** Na falha de entrada: reunião que só aceita quem tem login (convidado anônimo barrado). */
        static final Pattern SIGN_IN_REQUIRED = Pattern.compile("Sign in to join|sign in with your Google account|You can't join this video call|Only (people|users) (in|from) .+ can join", Pattern.CASE_INSENSITIVE);
        /** Aviso do Meet quando só o robô ficou na sala. */
        static final Pattern ALONE = Pattern.compile("You're the only one here|You are the only one here|No one else is here"
                + "|Você é a única pessoa aqui|Você é o único participante|Ninguém mais está aqui", Pattern.CASE_INSENSITIVE);
        static final Pattern ENDED = Pattern.compile("meeting has ended|You left the meeting|call has ended|Return to home screen|A reunião terminou|Você saiu da reunião|"
                + "A chamada terminou|Voltar para a tela inicial", Pattern.CASE_INSENSITIVE);

        private Sel() {}
    }

    private int seenMessages;

    @Override
    public void join(Page page, String url, String botName) {
        page.navigate(englishUi(url), new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(60_000));
        Dom.clickAny(page, 3000, Sel.DISMISS);
        Dom.clickAny(page, 4000, Sel.NO_MEDIA);
        Dom.clickAny(page, 2000, Sel.CLOSE_POPUP);   // balão de microfone ou câmera não encontrados   // "continuar sem microfone e câmera", quando o Meet pergunta
        // Convidado sem conta digita o nome; logado na conta do robô (#405) o Meet já mostra o botão de entrar.
        Dom.waitAny(page, 30_000, "campo de nome ou botão de entrar do Meet", joinScreen());
        if (Dom.visible(page, Sel.NAME_INPUT)) page.locator(Sel.NAME_INPUT).first().fill(botName);
        Dom.clickAny(page, 1500, Sel.MIC_OFF);
        Dom.clickAny(page, 1500, Sel.CAM_OFF);
        if (!Dom.clickAny(page, 15_000, Sel.JOIN)) throw new IllegalStateException("Não encontrei na tela: botão de entrar do Meet");
    }

    /**
     * Pede o Meet em inglês ({@code hl=en}). Logado na conta do robô (#405), o Meet segue a língua da conta e não a
     * do navegador, e todos os textos desta classe são em inglês.
     */
    static String englishUi(String url) {
        int hash = url.indexOf('#');
        String fragment = hash < 0 ? "" : url.substring(hash);
        String base = hash < 0 ? url : url.substring(0, hash);
        base = base.replaceAll("([?&])hl=[^&]*&?", "$1").replaceAll("[?&]$", "");
        return base + (base.contains("?") ? "&" : "?") + "hl=en" + fragment;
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

    /**
     * Quantas pessoas além do robô estão na chamada. O número vem do selo do botão "Pessoas"; o Meet esconde o
     * selo quando só tem uma pessoa na sala, então sem número contamos os quadros de vídeo (um por pessoa, o do
     * robô incluído) e, por fim, o aviso "você é o único aqui". -1 quando nada disso dá para ler.
     */
    /**
     * Total de pessoas na chamada (o robô incluído), ou -1. Na ordem: o número no botão "Pessoas" (ou em qualquer
     * botão de pessoas/participantes, no texto, no aria-label ou no selo ao lado), os itens do painel de pessoas
     * aberto, e os quadros com id de participante.
     */
    static final String COUNT_SCRIPT = """
            (sel) => {
              const num = (t) => { const m = (t || '').match(/\\d+/); return m ? parseInt(m[0], 10) : null; };
              const people = /people|everyone|participant|pessoas|todos|participantes/i;
              const buttons = [...document.querySelectorAll(sel)];
              document.querySelectorAll('button[aria-label]').forEach(b => {
                if (people.test(b.getAttribute('aria-label')) && !buttons.includes(b)) buttons.push(b);
              });
              for (const b of buttons) {
                let n = num(b.getAttribute('aria-label'));
                if (n === null) n = num(b.innerText);
                const box = b.parentElement;
                if (n === null && box && (box.innerText || '').length <= 12) n = num(box.innerText);
                if (n !== null && n > 0 && n < 1000) return n;
              }
              const items = document.querySelectorAll("[role='list'][aria-label*='Participant' i] [role='listitem'], [role='list'][aria-label*='Participante' i] [role='listitem']");
              if (items.length > 0) return items.length;
              const ids = new Set();
              document.querySelectorAll('[data-participant-id],[data-requested-participant-id]').forEach(e =>
                ids.add(e.getAttribute('data-participant-id') || e.getAttribute('data-requested-participant-id')));
              return ids.size > 0 ? ids.size : -1;
            }""";

    /** Para o log quando a contagem falha: os rótulos dos botões da tela (sem os textos da reunião). */
    @Override
    public String peopleDebug(Page page) {
        try {
            Object labels = page.evaluate("""
                    () => [...document.querySelectorAll('button[aria-label]')].map(b => {
                      const t = (b.innerText || '').replace(/\\s+/g, ' ').trim().slice(0, 20);
                      return b.getAttribute('aria-label').slice(0, 40) + (t ? ' [' + t + ']' : '');
                    }).slice(0, 40).join(' | ')""");
            return String.valueOf(labels);
        } catch (RuntimeException e) {
            return "sem leitura: " + e.getMessage();
        }
    }

    @Override
    public int othersCount(Page page) {
        int total;
        try {
            Object n = page.evaluate(COUNT_SCRIPT, Sel.PEOPLE);
            total = ((Number) n).intValue();
        } catch (RuntimeException e) {
            total = -1;
        }
        if (total < 0) return Dom.textVisible(page, Sel.ALONE) ? 0 : -1;
        return Math.max(0, total - 1);   // tira o próprio robô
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
