package app.ouvira.api.exception;

/** O fornecedor (Groq) pediu para esperar. A fila reagenda o job para depois de {@code retryAfterSec}. */
public class RateLimitedException extends RuntimeException {
    private final long retryAfterSec;

    public RateLimitedException(String message, long retryAfterSec) {
        super(message);
        this.retryAfterSec = retryAfterSec;
    }

    public long getRetryAfterSec() {
        return retryAfterSec;
    }
}
