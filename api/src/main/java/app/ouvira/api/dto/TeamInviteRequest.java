package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TeamInviteRequest(@NotBlank(message = "Informe o e-mail de quem você quer convidar.")
                                @Email(message = "E-mail inválido.") String email) {}
