package app.ouvira.api.dto;

import java.util.List;
import java.util.UUID;

/** Uma página de {@code GET /api/meetings}; {@code nextCursor} vai no cabeçalho X-Next-Cursor (null = fim da lista). */
public record MeetingPage(List<MeetingSummaryResponse> items, UUID nextCursor) {}
