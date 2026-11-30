package app.ouvira.api.exception;

public class TooManyRequestsException extends RuntimeException {
    public TooManyRequestsException() {
        super("Muitas tentativas. Espere um minuto e tente de novo.");
    }

    public TooManyRequestsException(String message) {
        super(message);
    }
}
