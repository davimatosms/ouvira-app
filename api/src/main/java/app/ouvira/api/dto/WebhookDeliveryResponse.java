package app.ouvira.api.dto;

import java.time.OffsetDateTime;

public record WebhookDeliveryResponse(Long id, String event, String status, int attempts, Integer statusCode,
                                      String error, OffsetDateTime createdAt, OffsetDateTime nextTryAt,
                                      OffsetDateTime deliveredAt) {}
