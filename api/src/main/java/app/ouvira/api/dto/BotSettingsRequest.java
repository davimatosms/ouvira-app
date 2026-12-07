package app.ouvira.api.dto;

import jakarta.validation.constraints.Size;

/** {@code rule}: TODAS, ORGANIZO, EXTERNOS ou NENHUMA. Campos ausentes ficam como estão. */
public record BotSettingsRequest(String rule, @Size(max = 60) String botName) {}
