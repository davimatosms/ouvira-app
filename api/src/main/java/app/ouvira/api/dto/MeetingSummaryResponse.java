package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * {@code source}: de onde veio o áudio (upload, extension, bot_meet, bot_teams).
 * {@code snippet}: trecho em volta da busca quando ela bateu fora do título; senão {@code null} (#244).
 */
public record MeetingSummaryResponse(java.util.UUID id, String title, String type, Integer durationSec,
                                     OffsetDateTime createdAt, String status, List<SpeakerResponse> speakers, String source,
                                     String snippet) {}
