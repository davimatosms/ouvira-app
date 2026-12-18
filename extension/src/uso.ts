// Bloco "Uso do mês" da tela de gravar (#401). Sem o uso da API (carregando ou API fora), o bloco
// não aparece, como no desenho 02b: antes ele mostrava um limite inventado de 10 h.
import { restamHoje, type Usage } from "./types";

/** Abaixo disso a linha de hoje fica em tom de aviso, como no app web (#455). */
export const HOJE_POUCO_MIN = 15;

/** "Restam 42 minutos hoje." (#474). Vazio sem o teto do dia. */
export function textoHoje(u: Usage | null): string {
  const resta = restamHoje(u);
  if (resta === null) return "";
  if (resta === 0) return "Você já usou os minutos de hoje. Amanhã o limite do dia recomeça.";
  const qtd = resta === 1 ? "1 minuto" : `${resta} minutos`;
  return `${resta === 1 ? "Resta" : "Restam"} ${qtd} hoje.${resta < HOJE_POUCO_MIN ? " Uma gravação mais longa que isso vai ser recusada no envio." : ""}`;
}

function htmlHoje(u: Usage): string {
  const texto = textoHoje(u);
  if (!texto) return "";
  const pouco = (restamHoje(u) ?? Infinity) < HOJE_POUCO_MIN;
  return `<div class="hoje${pouco ? " pouco" : ""}" id="uso-hoje">${texto}</div>`;
}

/** "3h 12min". */
export const horasEMinutos = (m: number) => `${Math.floor(m / 60)}h ${String(m % 60).padStart(2, "0")}min`;

/** HTML do bloco (divisória, rótulo e barra). Vazio sem o uso. Limite 0 ou negativo é sem limite: só o usado. */
export function htmlDoUso(u: Usage | null): string {
  if (!u || !Number.isFinite(u.minutesUsed)) return "";
  const usado = Math.max(0, Math.floor(u.minutesUsed));
  const divisoria = `<div style="border-top:1px solid var(--borda)"></div>`;
  if (!Number.isFinite(u.minutesLimit) || u.minutesLimit <= 0) {
    return `${divisoria}<div><div class="sec" style="font-weight:600;font-size:13px">Uso do mês · ${horasEMinutos(usado)}</div>${htmlHoje(u)}</div>`;
  }
  const pct = Math.min(100, (usado / u.minutesLimit) * 100);
  return `${divisoria}<div><div class="sec" style="font-weight:600;font-size:13px;margin-bottom:6px">Uso do mês · ${horasEMinutos(usado)} de ${horasEMinutos(u.minutesLimit)}</div>
      <div class="bar"><i style="width:${pct}%"></i></div>${htmlHoje(u)}</div>`;
}
