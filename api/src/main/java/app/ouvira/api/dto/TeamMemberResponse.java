package app.ouvira.api.dto;

import java.time.OffsetDateTime;

public record TeamMemberResponse(Long userId, String name, String email, String role, OffsetDateTime joinedAt) {}
