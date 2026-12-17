package app.ouvira.api.dto;

/**
 * Regra de entrada do robô. {@code inviteEmail}: e-mail da conta do robô para pôr no convite, assim ele entra sem
 * sala de espera (#466); {@code null} quando não configurado ({@code BOT_INVITE_EMAIL}).
 */
public record BotSettingsResponse(String rule, String botName, int maxConcurrent, String inviteEmail) {}
