package app.ouvira.api.provider;

import app.ouvira.api.model.IntegrationType;
import java.time.LocalDate;
import java.util.List;

/** Fornecedor de destino (Notion, Trello, Slack) para tarefas e resumo. Uma implementação por serviço. */
public interface TaskExporter {

    enum Content { TAREFAS, RESUMO }

    record Connection(String accessToken, String account) {}

    /** Database (Notion), lista (Trello) ou canal (Slack). {@code detail} é o contexto (ex.: o quadro). */
    record Target(String id, String name, String detail) {}

    record TaskItem(String text, String owner, LocalDate due) {}

    record Payload(Content content, String meetingTitle, String meetingUrl, String summaryMd,
                   List<String> decisions, List<TaskItem> tasks) {}

    /** {@code created}: páginas, cards ou mensagens criados. {@code url}: link do que foi criado, se o serviço devolve. */
    record Result(int created, String url) {}

    IntegrationType type();

    /** false quando faltam as variáveis de ambiente do serviço. */
    boolean available();

    /**
     * URL para onde mandar o usuário. {@code callbackUrl} é o callback da API (Notion e Slack);
     * {@code appReturnUrl} é a tela do front que recebe o token (Trello, que devolve o token no fragmento da URL).
     */
    String authorizationUrl(String state, String callbackUrl, String appReturnUrl);

    /** Troca o {@code code} do OAuth (Notion, Slack) ou valida o token direto (Trello). */
    Connection connect(String credential, String callbackUrl);

    List<Target> targets(String accessToken);

    Result export(String accessToken, String targetId, Payload payload);
}
