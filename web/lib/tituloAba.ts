/** Sufixo de todas as abas do app (#272). */
export const SUFIXO_ABA = "Ouvira";

/** "<nome> · Ouvira"; sem nome (vazio ou só espaços), usa o reserva, e sem reserva fica só "Ouvira". */
export function tituloAba(nome?: string | null, reserva?: string): string {
  const n = (nome ?? "").replace(/\s+/g, " ").trim() || (reserva ?? "").trim();
  return n ? `${n} · ${SUFIXO_ABA}` : SUFIXO_ABA;
}
