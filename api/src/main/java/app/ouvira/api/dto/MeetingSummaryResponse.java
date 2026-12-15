package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/** {@code source}: de onde veio o áudio (upload, extension, bot_meet, bot_teams). */
public record MeetingSummaryResponse(java.util.UUID id, String title, String type, Integer durationSec,
                                     OffsetDateTime createdAt, String status, List<SpeakerResponse> speakers, String source) {}
