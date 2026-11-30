package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record MeetingSummaryResponse(Long id, String title, String type, Integer durationSec,
                                     OffsetDateTime createdAt, String status, List<SpeakerResponse> speakers) {}
