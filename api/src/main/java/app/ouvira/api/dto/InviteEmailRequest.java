package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record InviteEmailRequest(
        @NotBlank(message = "Informe o e-mail de quem vai ser convidado.")
        @Size(max = 254, message = "Esse e-mail é longo demais.")
        @Email(message = "Esse e-mail não parece válido.")
        @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s.]{2,}$", message = "Esse e-mail não parece válido.")
        String email) {}
