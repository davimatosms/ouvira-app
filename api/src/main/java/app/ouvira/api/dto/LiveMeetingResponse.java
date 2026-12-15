package app.ouvira.api.dto;

/** Reunião ao vivo: {@code nextSeq} é o número do próximo trecho que a API espera. */
public record LiveMeetingResponse(Long id, String status, int nextSeq) {}
