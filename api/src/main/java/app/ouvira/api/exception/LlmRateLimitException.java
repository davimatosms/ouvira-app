package app.ouvira.api.exception;

/** A cota da Groq acabou (HTTP 429) e as tentativas se esgotaram. */
public class LlmRateLimitException extends LlmException {
    public LlmRateLimitException(String message) {
        super(message);
    }
}
