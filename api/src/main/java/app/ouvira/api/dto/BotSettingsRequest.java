package app.ouvira.api.dto;

import jakarta.validation.constraints.Size;

/** {@code rule}: TODAS, ORGANIZO, EXTERNOS ou NENHUMA. Campos ausentes ficam como estão. */
public record BotSettingsRequest(
        @Size(max = 20, message = "A regra do robô pode ter até 20 caracteres.") String rule,
        @Size(max = 60, message = "O nome do robô pode ter até 60 caracteres.") String botName) {}
