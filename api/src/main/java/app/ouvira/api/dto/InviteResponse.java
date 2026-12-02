package app.ouvira.api.dto;

import app.ouvira.api.model.Invite;
import java.time.Instant;

/** {@code link} (com o código) só vem ao criar ou reenviar; o código não fica guardado. */
public record InviteResponse(long id, String email, Invite.Status status, Instant createdAt, Instant expiresAt,
                             Instant sentAt, Instant usedAt, Instant revokedAt, String link) {

    public static InviteResponse of(Invite i, Instant now, String link) {
        return new InviteResponse(i.getId(), i.getEmail(), i.status(now), i.getCreatedAt(), i.getExpiresAt(),
                i.getSentAt(), i.getUsedAt(), i.getRevokedAt(), link);
    }
}
