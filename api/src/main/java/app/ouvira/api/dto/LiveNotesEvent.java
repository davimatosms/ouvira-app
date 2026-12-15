package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/** Evento SSE {@code live.notes}: as notas ao vivo mudaram. */
public record LiveNotesEvent(String notesMd, OffsetDateTime updatedAt) {}
