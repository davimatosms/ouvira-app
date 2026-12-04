package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/** {@code status}: {@code "pendente"}, {@code "aceito"} ou {@code "recusado"}. */
public record TeamInviteResponse(Long id, Long teamId, String teamName, String email, String status,
                                 String invitedByName, OffsetDateTime createdAt) {}
