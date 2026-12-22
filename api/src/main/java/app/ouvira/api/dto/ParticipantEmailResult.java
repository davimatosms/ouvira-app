package app.ouvira.api.dto;

/**
 * Resultado do envio manual, que acontece depois da resposta. {@code sent} (pedidos aceitos, sem garantia de entrega) inclui, de propósito, quem se descadastrou (nada sai para essas pessoas).
 * {@code skipped}: e-mail do dono, quem já estava registrado ou limite atingido.
 * {@code limit}: null, "DAY" (teto de hoje, da pessoa ou global) ou "MEETING" (50 destinatários da reunião).
 */
public record ParticipantEmailResult(int sent, int skipped, String limit) {}
