// Aviso de cota na pílula (#215). Só o content script importa este arquivo (ele precisa sair num arquivo
// único): não importe nada aqui nem use este módulo no popup ou no service worker.

/** Abaixo disso a pílula avisa quanto falta. */
export const AVISO_COTA_MS = 10 * 60_000;

/**
 * Texto do aviso, ou null se não há o que avisar.
 * @param cotaMs minutos que faltavam no plano quando a gravação começou, em ms (undefined = sem limite ou sem dado)
 * @param gravadoMs quanto já foi gravado nesta reunião
 */
export function avisoCota(cotaMs: number | undefined, gravadoMs: number): string | null {
  if (cotaMs === undefined || !Number.isFinite(cotaMs)) return null;
  const resta = cotaMs - gravadoMs;
  if (resta <= 0) return "Os minutos do seu plano acabaram. A gravação continua.";
  if (resta > AVISO_COTA_MS) return null;
  const min = Math.ceil(resta / 60_000);
  return min === 1 ? "Falta 1 min do seu plano" : `Faltam ${min} min do seu plano`;
}
