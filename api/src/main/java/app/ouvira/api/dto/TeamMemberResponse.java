package app.ouvira.api.dto;

import java.util.UUID;

import java.time.OffsetDateTime;

public record TeamMemberResponse(UUID userId, String name, String email, String role, OffsetDateTime joinedAt) {}
