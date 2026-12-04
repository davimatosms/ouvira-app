package app.ouvira.api.exception;

/** A integração não está configurada neste servidor (faltam as variáveis de ambiente). */
public class IntegrationUnavailableException extends RuntimeException {
    public IntegrationUnavailableException(String message) {
        super(message);
    }
}
