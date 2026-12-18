import type { Me } from "./types";

/** Abaixo disso a tela avisa que um arquivo mais longo será recusado (#455). */
export const DAILY_LOW_MIN = 15;

/**
 * Minutos que ainda restam hoje, pela mesma conta que a API usa para recusar o envio.
 * Sem os campos novos (API antiga), devolve null e a tela fica como era.
 */
export function dailyLeft(me: Me | null | undefined): number | null {
  const u = me?.usage;
  if (!u?.dailyLimit) return null;
  return Math.max(0, u.dailyLimit - (u.minutesToday ?? 0));
}
