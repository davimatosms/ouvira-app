package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailVerifyRequest(
        @NotBlank(message = "Informe seu e-mail.") @Size(max = 254, message = "Esse e-mail é longo demais.") String email,
        @NotBlank(message = "Informe o código.") @Size(max = 10, message = "Código inválido.") String code,
        @Size(max = 64, message = "Convite inválido.") String inviteCode) {

    public EmailVerifyRequest(String email, String code) {
        this(email, code, null);
    }
}
