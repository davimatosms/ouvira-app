package app.ouvira.api.exception;

/** Falha ao falar com o LLM (resposta inválida ou erro HTTP). */
public class LlmException extends RuntimeException {
    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
