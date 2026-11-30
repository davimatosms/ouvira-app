package app.ouvira.api.exception;

/** Falha que não adianta tentar de novo (ex.: reunião maior que 2 h). */
public class PermanentJobException extends RuntimeException {
    public PermanentJobException(String message) {
        super(message);
    }
}
