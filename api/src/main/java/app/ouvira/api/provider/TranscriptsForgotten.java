package app.ouvira.api.provider;

/**
 * Reunião ou conta apagada: os textos guardados em memória saem junto. {@code meetingId} nulo (conta apagada)
 * limpa tudo.
 */
public record TranscriptsForgotten(Long meetingId) {}
