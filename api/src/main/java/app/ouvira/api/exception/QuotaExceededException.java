package app.ouvira.api.exception;

public class QuotaExceededException extends RuntimeException {
    public QuotaExceededException(int minutesLimit) {
        super("Você atingiu o limite de " + minutesLimit + " minutos de áudio neste mês.");
    }

    private QuotaExceededException(String message, boolean ignored) {
        super(message);
    }

    /** Teto diário por usuário, para ninguém consumir sozinho a cota da Groq de todos. */
    public static QuotaExceededException daily(int minutesLimit) {
        return new QuotaExceededException("Você atingiu o limite diário de " + minutesLimit
                + " minutos de áudio. Tente de novo amanhã.", true);
    }
}
