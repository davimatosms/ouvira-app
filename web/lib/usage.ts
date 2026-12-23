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

/**
 * O menor saldo que vale agora: o do dia ou o do mês (#524). Com o mês esgotado não se fala em minutos de hoje.
 * Sem os dados da API, devolve null.
 */
export function saldoQueVale(me: Me | null | undefined): { minutos: number; periodo: "dia" | "mes" } | null {
  const u = me?.usage;
  const dia = dailyLeft(me);
  const mes = u?.minutesLimit ? Math.max(0, u.minutesLimit - u.minutesUsed) : null;
  if (mes !== null && (dia === null ? mes === 0 : mes <= dia)) return { minutos: mes, periodo: "mes" };
  return dia === null ? null : { minutos: dia, periodo: "dia" };
}

/**
 * Por que a reunião vai demorar. A API só manda a previsão; acima de "em alguns minutos" ela só vem da cota
 * de transcrição (QueueService: a fila em si não entra na conta).
 */
export function motivoDaEspera(etaText: string | null | undefined): string | null {
  return etaText && etaText !== "em alguns minutos"
    ? "A Ouvira tem um limite de uso por hora e por dia, dividido entre todas as contas. Sua reunião continua assim que houver espaço."
    : null;
}
