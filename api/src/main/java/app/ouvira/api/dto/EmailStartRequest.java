package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailStartRequest(
        @NotBlank(message = "Informe seu e-mail.")
        @Size(max = 254, message = "Esse e-mail é longo demais.")
        @Email(message = "Esse e-mail não parece válido.")
        @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s.]{2,}$", message = "Esse e-mail não parece válido.")
        String email,
        String turnstileToken,
        @Size(max = 64, message = "Convite inválido.") String inviteCode) {

    public EmailStartRequest(String email, String turnstileToken) {
        this(email, turnstileToken, null);
    }
}
