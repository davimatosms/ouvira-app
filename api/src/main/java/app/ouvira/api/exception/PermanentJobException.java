package app.ouvira.api.exception;

import app.ouvira.api.model.MeetingErrorCode;

/** Falha que não adianta tentar de novo (ex.: reunião maior que 2 h). */
public class PermanentJobException extends RuntimeException {

    private final MeetingErrorCode code;

    public PermanentJobException(MeetingErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public MeetingErrorCode getCode() { return code; }
}
