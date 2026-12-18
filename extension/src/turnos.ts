// #471: a linha do tempo de quem falou, do lado de quem envia. O content script do Meet a monta (src/falantes.ts)
// e deixa no chrome.storage.local; o background a lê para o offscreen (que não tem chrome.storage), e aqui ela é
// conferida e vira o campo `speakers`.

/** Igual a CHAVE_FALANTES em falantes.ts (o content script não importa daqui). */
export const CHAVE_FALANTES = "falantes";

export interface Turno { name: string; startMs: number; endMs: number }

/** Só os trechos bem formados, nos limites da API (#470). Qualquer outra coisa vira lista vazia. */
export function turnosValidos(valor: unknown): Turno[] {
  if (!Array.isArray(valor)) return [];
  return valor.filter((t): t is Turno =>
    !!t && typeof t === "object"
    && typeof t.name === "string" && t.name.trim().length > 0 && t.name.length <= 200
    && Number.isFinite(t.startMs) && Number.isFinite(t.endMs) && t.startMs >= 0 && t.endMs > t.startMs,
  ).slice(-20_000).map((t) => ({ name: t.name.trim(), startMs: Math.round(t.startMs), endMs: Math.round(t.endMs) }));
}

/** O corpo que a API espera, ou null quando não há o que mandar (aí o campo nem vai). */
export const corpoFalantes = (turnos: Turno[] | undefined) =>
  turnos?.length ? JSON.stringify({ turns: turnos }) : null;
