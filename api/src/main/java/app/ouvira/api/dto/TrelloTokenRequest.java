package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TrelloTokenRequest(@NotBlank(message = "Token do Trello ausente.") @Size(max = 200, message = "Token inválido.") String token) {}
