package app.ouvira.api.exception;

public class TooManyRequestsException extends RuntimeException {
    /** Segundos até poder tentar de novo; 0 quando não se sabe (sem cabeçalho Retry-After). */
    private final long retryAfterSec;

    public TooManyRequestsException() {
        this("Muitas tentativas. Espere um minuto e tente de novo.");
    }

    public TooManyRequestsException(String message) {
        this(message, 0);
    }

    public TooManyRequestsException(String message, long retryAfterSec) {
        super(message);
        this.retryAfterSec = retryAfterSec;
    }

    public long getRetryAfterSec() {
        return retryAfterSec;
    }
}
