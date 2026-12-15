package app.ouvira.api.dto;

/** Resposta do upload e do reprocessamento: onde a reunião está na fila. */
public record QueueResponse(java.util.UUID id, String status, long queuePosition, String etaText) {}
