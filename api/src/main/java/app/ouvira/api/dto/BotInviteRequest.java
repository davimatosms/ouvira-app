package app.ouvira.api.dto;

import jakarta.validation.constraints.NotNull;

/** Pôr ({@code true}) ou tirar o robô dos convidados de um evento da agenda (#472). */
public record BotInviteRequest(@NotNull Boolean invited) {}
