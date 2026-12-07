package app.ouvira.bot.platform;

import com.microsoft.playwright.Page;
import java.util.List;

/**
 * Uma plataforma de reunião. Cada implementação concentra TODOS os seletores e textos da interface daquela
 * plataforma numa classe só (quando o Google ou a Microsoft mudarem a tela, só ela precisa de ajuste).
 */
public interface MeetingBot {

    /** O que a página mostra agora. */
    enum PageState { LOBBY, IN_CALL, DENIED, REMOVED, ENDED, UNKNOWN }

    /** Abre o link, entra como convidado com o nome do robô, sem microfone nem câmera, e clica em entrar. */
    void join(Page page, String url, String botName);

    PageState state(Page page);

    /** Pessoas na chamada além do robô, ou -1 se não deu para contar. */
    int othersCount(Page page);

    /** Posta uma mensagem no chat de todos. */
    void sendChat(Page page, String text);

    /** Mensagens do chat que apareceram desde a última chamada (só o texto). */
    List<String> newChatMessages(Page page);

    /** Sai da chamada (melhor esforço). */
    void leave(Page page);
}
