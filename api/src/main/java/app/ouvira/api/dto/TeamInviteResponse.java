package app.ouvira.api.dto;

import java.util.UUID;

import java.time.OffsetDateTime;

/** {@code status}: {@code "pendente"}, {@code "aceito"} ou {@code "recusado"}. */
public record TeamInviteResponse(UUID id, UUID teamId, String teamName, String email, String status,
                                 String invitedByName, OffsetDateTime createdAt) {}
