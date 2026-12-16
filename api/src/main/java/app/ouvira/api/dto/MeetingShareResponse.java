package app.ouvira.api.dto;

import java.util.UUID;

import java.time.OffsetDateTime;

/** Reunião compartilhada com uma equipe. */
public record MeetingShareResponse(UUID meetingId, UUID teamId, String teamName, OffsetDateTime sharedAt) {}
