// #374: a barra de envio do popup precisa de nome, senão o leitor de tela lê só "barra de progresso, 40%".

export const NOME_BARRA_ENVIO = "Envio da gravação";

/** Porcentagem inteira de 0 a 100 para um progresso de 0 a 1 (valores fora disso ou inválidos ficam na borda). */
export function porcentagem(progresso: number): number {
  if (!Number.isFinite(progresso)) return 0;
  return Math.min(100, Math.max(0, Math.round(progresso * 100)));
}

/** HTML da barra de envio, com papel, nome e valor para o leitor de tela. */
export function barraEnvio(pct: number): string {
  return `<div class="bar" role="progressbar" aria-label="${NOME_BARRA_ENVIO}" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100" aria-valuetext="${pct}%"><i style="width:${pct}%"></i></div>`;
}
