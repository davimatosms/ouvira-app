package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateMeRequest(
        @NotBlank(message = "Informe seu nome.") @Size(max = 100, message = "Esse nome é longo demais.") String name) {}
