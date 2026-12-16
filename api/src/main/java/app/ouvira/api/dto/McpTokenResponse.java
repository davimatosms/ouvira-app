package app.ouvira.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.UUID;

/** {@code token} só vem na criação (a única vez em que aparece); depois só o {@code prefix}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record McpTokenResponse(UUID id, String name, String prefix, OffsetDateTime createdAt,
                               OffsetDateTime lastUsedAt, String token) {}
