package app.ouvira.api.exception;

/** Perguntar indisponível agora (cota gratuita da Groq do dia reservada para as reuniões). */
public class AskUnavailableException extends RuntimeException {
    public AskUnavailableException(String message) {
        super(message);
    }
}
