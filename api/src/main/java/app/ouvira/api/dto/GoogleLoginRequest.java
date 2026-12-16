package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code inviteCode} só importa no beta fechado, no primeiro login. */
public record GoogleLoginRequest(
        @NotBlank(message = "Token do Google ausente.")
        @Size(max = 8192, message = "O token do Google pode ter até 8192 caracteres.") String idToken,
        @Size(max = 64, message = "Convite inválido.") String inviteCode) {

    public GoogleLoginRequest(String idToken) {
        this(idToken, null);
    }
}
