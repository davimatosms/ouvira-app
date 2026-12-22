export type EnvioTranscricao = { sent: number; skipped: number; limitReached: boolean };

const pessoas = (n: number) => `${n} ${n === 1 ? "pessoa" : "pessoas"}`;

/** Texto do resultado do envio (#503). Nunca diz qual endereço ficou de fora. */
export function resultadoEnvio({ sent, skipped, limitReached }: EnvioTranscricao): { tone: "ok" | "warn"; texto: string } {
  const partes = [sent ? `Transcrição enviada para ${pessoas(sent)}.` : "Nenhum e-mail novo foi enviado."];
  if (skipped) partes.push(`${skipped === 1 ? "1 endereço ficou" : `${skipped} endereços ficaram`} de fora (o seu, quem já tinha recebido ou falha no envio).`);
  if (limitReached) partes.push("O limite de envios foi atingido; tente de novo amanhã.");
  return { tone: sent && !limitReached ? "ok" : "warn", texto: partes.join(" ") };
}
