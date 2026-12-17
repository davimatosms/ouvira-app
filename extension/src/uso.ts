// Bloco "Uso do mês" da tela de gravar (#401). Sem o uso da API (carregando ou API fora), o bloco
// não aparece, como no desenho 02b: antes ele mostrava um limite inventado de 10 h.
import type { Usage } from "./types";

/** "3h 12min". */
export const horasEMinutos = (m: number) => `${Math.floor(m / 60)}h ${String(m % 60).padStart(2, "0")}min`;

/** HTML do bloco (divisória, rótulo e barra). Vazio sem o uso. Limite 0 ou negativo é sem limite: só o usado. */
export function htmlDoUso(u: Usage | null): string {
  if (!u || !Number.isFinite(u.minutesUsed)) return "";
  const usado = Math.max(0, Math.floor(u.minutesUsed));
  const divisoria = `<div style="border-top:1px solid var(--borda)"></div>`;
  if (!Number.isFinite(u.minutesLimit) || u.minutesLimit <= 0) {
    return `${divisoria}<div><div class="sec" style="font-weight:600;font-size:13px">Uso do mês · ${horasEMinutos(usado)}</div></div>`;
  }
  const pct = Math.min(100, (usado / u.minutesLimit) * 100);
  return `${divisoria}<div><div class="sec" style="font-weight:600;font-size:13px;margin-bottom:6px">Uso do mês · ${horasEMinutos(usado)} de ${horasEMinutos(u.minutesLimit)}</div>
      <div class="bar"><i style="width:${pct}%"></i></div></div>`;
}
