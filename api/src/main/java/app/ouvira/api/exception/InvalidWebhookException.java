package app.ouvira.api.exception;

/** Webhook sem assinatura válida ou ilegível: 400. */
public class InvalidWebhookException extends RuntimeException {
    public InvalidWebhookException(String message) {
        super(message);
    }
}
