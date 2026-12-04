package app.ouvira.api.exception;

/** Falha ao falar com o Notion, o Trello ou o Slack. A mensagem já vai em PT-BR para o usuário. */
public class IntegrationProviderException extends RuntimeException {

    public enum Kind { AUTH, RATE_LIMIT, BAD_TARGET, FAILED }

    private final Kind kind;

    public IntegrationProviderException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind getKind() { return kind; }
}
