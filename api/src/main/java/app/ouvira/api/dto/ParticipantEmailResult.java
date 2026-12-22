package app.ouvira.api.dto;

/**
 * Resultado do envio manual. {@code sent} inclui, de propósito, quem se descadastrou (nada sai para essas pessoas).
 * {@code skipped}: e-mail do dono, quem já tinha recebido, limite atingido ou falha no envio.
 * {@code limit}: null, "DAY" (teto de hoje, da pessoa ou global) ou "MEETING" (50 destinatários da reunião).
 */
public record ParticipantEmailResult(int sent, int skipped, String limit) {}
