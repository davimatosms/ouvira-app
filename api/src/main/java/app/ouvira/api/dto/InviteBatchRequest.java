package app.ouvira.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record InviteBatchRequest(
        @NotNull(message = "Informe quantas pessoas convidar.")
        @Min(value = 1, message = "Convide pelo menos 1 pessoa.")
        @Max(value = 200, message = "Convide no máximo 200 pessoas por vez.")
        Integer count) {}
