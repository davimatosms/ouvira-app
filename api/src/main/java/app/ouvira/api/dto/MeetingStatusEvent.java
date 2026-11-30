package app.ouvira.api.dto;

/** Status para o SSE. {@code queuePosition} e {@code etaText} só vêm enquanto a reunião está na fila ou processando. */
public record MeetingStatusEvent(String status, String step, int progress, Long queuePosition, String etaText) {
    public MeetingStatusEvent(String status, String step, int progress) {
        this(status, step, progress, null, null);
    }
}
