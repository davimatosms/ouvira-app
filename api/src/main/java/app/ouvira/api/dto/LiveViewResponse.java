package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/** Estado da reunião ao vivo, para a tela abrir no meio dela. */
public record LiveViewResponse(java.util.UUID id, String status, int nextSeq, long transcribedMs, String notesMd,
                               OffsetDateTime notesUpdatedAt, List<LiveSegmentEvent> segments, boolean paused) {}
