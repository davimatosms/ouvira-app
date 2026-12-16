// Barrinhas do medidor de volume na pílula (#253). Só o content.ts importa este módulo, para o Vite
// embuti-lo no content.js (arquivo único).

export const BARRAS = 4;
// Igual a LIMIAR_SOM em silencio.ts (aquele módulo é do offscreen, então fica copiado aqui).
const LIMIAR_SOM = 0.005;
// Faixa em dBFS que acende da 1ª à última barra: de quase silêncio (-46) até voz alta (-16).
const DB_MIN = -46;
const DB_MAX = -16;

/** Quantas barrinhas acendem para um nível RMS (0 a 1). Silêncio apaga todas. */
export function barrasAcesas(rms: number): number {
  if (!Number.isFinite(rms) || rms < LIMIAR_SOM) return 0;
  const db = 20 * Math.log10(rms);
  const n = Math.ceil(((db - DB_MIN) / (DB_MAX - DB_MIN)) * BARRAS);
  return Math.min(BARRAS, Math.max(1, n));
}
