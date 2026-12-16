// Texto do selo do ícone durante a gravação (#269): os minutos gravados, ou "II" na pausa.
import { elapsedMs, type RecState } from "./types";

/** De quanto em quanto tempo o offscreen pede para o service worker atualizar o selo. */
export const SELO_A_CADA_MS = 15_000;

/** "0m" a "99m"; de 100 min em diante, as horas inteiras ("1h", "2h"). */
export function textoDosMinutos(ms: number) {
  const min = Math.max(0, Math.floor(ms / 60_000));
  return min < 100 ? `${min}m` : `${Math.floor(min / 60)}h`;
}

/** Gravando: os minutos; pausado: "II"; fora da gravação: sem selo. */
export function textoDoSelo(rec: RecState | undefined, agora = Date.now()) {
  if (rec?.status === "paused") return "II";
  if (rec?.status === "recording") return textoDosMinutos(elapsedMs(rec, agora));
  return "";
}
