package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginRequest(@NotBlank(message = "Token do Google ausente.") String idToken) {}
