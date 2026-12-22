package app.ouvira.api.exception;

/** O fornecedor (Groq) pediu para esperar. A fila reagenda o job para depois de {@code retryAfterSec}. */
public class RateLimitedException extends RuntimeException {
    private final long retryAfterSec;

    private final long pendingAudioSec;

    public RateLimitedException(String message, long retryAfterSec) {
        this(message, retryAfterSec, 0);
    }

    /** {@code pendingAudioSec}: áudio que ainda falta transcrever (0 quando o fornecedor não informa). */
    public RateLimitedException(String message, long retryAfterSec, long pendingAudioSec) {
        super(message);
        this.retryAfterSec = retryAfterSec;
        this.pendingAudioSec = pendingAudioSec;
    }

    public long getPendingAudioSec() {
        return pendingAudioSec;
    }

    public long getRetryAfterSec() {
        return retryAfterSec;
    }
}
