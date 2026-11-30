package app.ouvira.api.exception;

public class QuotaExceededException extends RuntimeException {
    public QuotaExceededException(int minutesLimit) {
        super("Você atingiu o limite de " + minutesLimit + " minutos de áudio neste mês.");
    }
}
