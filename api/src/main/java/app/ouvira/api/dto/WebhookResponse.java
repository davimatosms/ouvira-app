package app.ouvira.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.List;

/** {@code secret} só vem na criação (a única vez em que aparece). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WebhookResponse(Long id, String url, List<String> events, boolean active, int failureCount,
                              String disabledReason, OffsetDateTime createdAt, String secret) {}
