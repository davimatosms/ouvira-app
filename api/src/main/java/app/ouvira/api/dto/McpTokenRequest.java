package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record McpTokenRequest(
        @NotBlank(message = "Dê um nome ao token (ex.: Claude).")
        @Size(max = 60, message = "O nome pode ter no máximo 60 caracteres.")
        String name) {}
