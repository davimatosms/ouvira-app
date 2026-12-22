package app.ouvira.api.dto;

/**
 * Resultado do envio manual. {@code sent} inclui, de propósito, quem se descadastrou (nada sai para essas pessoas).
 * {@code skipped}: e-mail do dono, quem já tinha recebido, limite atingido ou falha no envio.
 */
public record ParticipantEmailResult(int sent, int skipped, boolean limitReached) {}
