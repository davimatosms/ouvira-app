package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BotJoinRequest(
        @NotBlank(message = "Informe o link da reunião.")
        @Size(max = 2000, message = "O link da reunião pode ter até 2000 caracteres.") String meetingUrl) {}
