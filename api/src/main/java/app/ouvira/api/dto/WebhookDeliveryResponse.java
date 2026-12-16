package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record WebhookDeliveryResponse(UUID id, String event, String status, int attempts, Integer statusCode,
                                      String error, OffsetDateTime createdAt, OffsetDateTime nextTryAt,
                                      OffsetDateTime deliveredAt) {}
