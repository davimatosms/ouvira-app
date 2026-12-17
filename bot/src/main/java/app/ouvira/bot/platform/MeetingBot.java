package app.ouvira.bot.platform;

import com.microsoft.playwright.Page;
import java.util.List;

/**
 * Uma plataforma de reunião. Cada implementação concentra TODOS os seletores e textos da interface daquela
 * plataforma numa classe só (quando o Google ou a Microsoft mudarem a tela, só ela precisa de ajuste).
 */
public interface MeetingBot {

    /**
     * O que a página mostra agora. {@code GONE}: a aba fechou ou travou (o navegador caiu), não há mais tela para
     * ler (#394).
     */
    enum PageState { LOBBY, IN_CALL, DENIED, REMOVED, ENDED, UNKNOWN, GONE }

    /** Por que a entrada falhou, lido da tela depois da falha, para a pessoa saber o que fazer. */
    enum JoinProblem { INVALID_LINK, SIGN_IN_REQUIRED, UNKNOWN }

    /** Abre o link, entra como convidado com o nome do robô, sem microfone nem câmera, e clica em entrar. */
    void join(Page page, String url, String botName);

    PageState state(Page page);

    /** Depois de um {@link #join} que falhou: o motivo que a tela mostra, ou {@code UNKNOWN}. Nunca lança. */
    default JoinProblem joinProblem(Page page) { return JoinProblem.UNKNOWN; }

    /** Pessoas na chamada além do robô, ou -1 se não deu para contar. */
    int othersCount(Page page);

    /** Uma linha para o log quando a contagem falha (os botões que a tela mostra). Nunca lança. */
    default String peopleDebug(Page page) { return ""; }

    /**
     * Nomes de quem está na chamada agora, sem o robô, lidos do painel de pessoas. Lista vazia se o painel não deu
     * para ler. Pode abrir e fechar painéis, mas deixa o chat aberto de novo. Nunca lança.
     */
    default List<String> participantNames(Page page, String botName) { return List.of(); }

    /** Posta uma mensagem no chat de todos. */
    void sendChat(Page page, String text);

    /** Mensagens do chat que apareceram desde a última chamada (só o texto). */
    List<String> newChatMessages(Page page);

    /** Sai da chamada (melhor esforço). */
    void leave(Page page);
}
