package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TeamInviteRequest(
        @NotBlank(message = "Informe o e-mail de quem você quer convidar.")
        @Size(max = 254, message = "Esse e-mail é longo demais.")
        @Email(message = "E-mail inválido.") String email) {}
