export type EnvioTranscricao = { sent: number; skipped: number; limit: "DAY" | "MEETING" | null };

const pessoas = (n: number) => `${n} ${n === 1 ? "pessoa" : "pessoas"}`;

/** Texto do resultado do envio (#503). Nunca diz qual endereço ficou de fora nem que alguém se descadastrou. */
export function resultadoEnvio({ sent, skipped, limit }: EnvioTranscricao): { tone: "ok" | "warn"; texto: string } {
  // "registrado", não "enviado": a contagem inclui quem se descadastrou, para quem nada sai
  const partes = [sent ? `Pedido de envio registrado para ${pessoas(sent)}.` : "Nenhum pedido novo de envio foi registrado."];
  if (skipped) {
    const porque = limit ? "" : " (o seu, quem já estava registrado ou falha no envio)";
    partes.push(`${skipped === 1 ? "1 endereço ficou" : `${skipped} endereços ficaram`} de fora${porque}.`);
  }
  if (limit === "DAY") partes.push("O limite de envios de hoje acabou; dá para enviar amanhã.");
  if (limit === "MEETING") partes.push("Esta reunião já chegou ao limite de 50 destinatários.");
  return { tone: sent && !limit ? "ok" : "warn", texto: partes.join(" ") };
}
