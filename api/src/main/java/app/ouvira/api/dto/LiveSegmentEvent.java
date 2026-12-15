package app.ouvira.api.dto;

/** Evento SSE {@code live.segment}: um trecho novo da transcrição ao vivo (ainda sem falante). */
public record LiveSegmentEvent(long id, int startMs, int endMs, String text) {}
