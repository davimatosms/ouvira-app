package app.ouvira.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;

/** {@code token} só vem na criação (a única vez em que aparece); depois só o {@code prefix}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record McpTokenResponse(Long id, String name, String prefix, OffsetDateTime createdAt,
                               OffsetDateTime lastUsedAt, String token) {}
