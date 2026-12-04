package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/** Reunião compartilhada com uma equipe. */
public record MeetingShareResponse(Long meetingId, Long teamId, String teamName, OffsetDateTime sharedAt) {}
