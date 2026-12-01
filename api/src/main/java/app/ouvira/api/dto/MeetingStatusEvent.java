package app.ouvira.api.dto;

import app.ouvira.api.model.MeetingErrorCode;

/**
 * Status para o SSE. {@code queuePosition} e {@code etaText} só vêm enquanto a reunião está na fila ou processando;
 * {@code errorCode} só quando ela falhou.
 */
public record MeetingStatusEvent(String status, String step, int progress, Long queuePosition, String etaText,
                                 MeetingErrorCode errorCode) {
    public MeetingStatusEvent(String status, String step, int progress) {
        this(status, step, progress, null, null, null);
    }
}
