package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/** Reunião de uma equipe: os campos de {@link MeetingSummaryResponse} mais quem gravou. */
public record TeamMeetingResponse(Long id, String title, String type, Integer durationSec, OffsetDateTime createdAt,
                                  String status, List<SpeakerResponse> speakers, boolean mine, String ownerName) {}
