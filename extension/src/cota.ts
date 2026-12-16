// #215: quanto falta da cota do mês e quando a pílula avisa. Sem chrome e sem rede.

/** Avisa quando falta este tanto, ou menos, para o limite do mês. */
export const MINUTOS_PARA_AVISAR = 10;

export interface CotaMes {
  minutesUsed: number;
  /** null: plano sem limite. A pílula não avisa. */
  minutesLimit: number | null;
}

export type FaseCota = "nenhum" | "perto" | "acabou";

export interface AvisoCota {
  fase: FaseCota;
  texto: string | null;
}

export const AVISO_INICIAL: AvisoCota = { fase: "nenhum", texto: null };

/** O que veio do GET /api/me. Dado ruim vira null: a pílula fica calada. */
export function lerCota(v: unknown): CotaMes | null {
  if (!v || typeof v !== "object") return null;
  const o = v as { minutesUsed?: unknown; minutesLimit?: unknown };
  if (!Object.prototype.hasOwnProperty.call(o, "minutesLimit")) return null;
  const used = o.minutesUsed;
  const lim = o.minutesLimit;
  if (typeof used !== "number" || !Number.isFinite(used) || used < 0) return null;
  if (lim === null) return { minutesUsed: used, minutesLimit: null };
  if (typeof lim !== "number" || !Number.isFinite(lim) || lim < 0) return null;
  return { minutesUsed: used, minutesLimit: lim };
}

/**
 * Minutos que ainda cabem no mês, já descontando o que esta gravação somou.
 * `gravadoMs` é só o tempo gravado (a pausa não entra). null = sem limite.
 */
export function minutosRestantes(cota: CotaMes, gravadoMs: number): number | null {
  if (cota.minutesLimit == null) return null;
  if (!Number.isFinite(gravadoMs) || gravadoMs < 0) return null;
  return cota.minutesLimit - cota.minutesUsed - gravadoMs / 60_000;
}

/**
 * Uma vez ao cruzar 10 min restantes, outra ao chegar a 0.
 * Enquanto a fase não muda, devolve o mesmo objeto (o tick não redesenha).
 */
export function avisoDaCota(anterior: AvisoCota, restantesMin: number | null): AvisoCota {
  if (restantesMin == null) return anterior.texto == null ? anterior : AVISO_INICIAL;
  if (anterior.fase === "acabou") return anterior;
  if (restantesMin <= 0) return { fase: "acabou", texto: "Faltam 0 min do seu plano" };
  if (restantesMin <= MINUTOS_PARA_AVISAR) {
    if (anterior.fase === "perto") return anterior;
    return { fase: "perto", texto: `Faltam ${Math.ceil(restantesMin)} min do seu plano` };
  }
  return anterior.texto == null ? anterior : AVISO_INICIAL;
}
