import { chaveDia, hora, somaDias, type Item } from "@/lib/agendaCalendario";

const maiuscula = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);
const pt = (d: Date, o: Intl.DateTimeFormatOptions) => d.toLocaleDateString("pt-BR", o);

/** "Quarta, 16 de dezembro" (com o ano, se não for o de hoje). */
export function tituloDia(d: Date, hoje: Date) {
  const s = maiuscula(pt(d, { weekday: "long", day: "numeric", month: "long" }).replace("-feira", ""));
  return d.getFullYear() === hoje.getFullYear() ? s : `${s} de ${d.getFullYear()}`;
}
export const tituloMes = (d: Date) => maiuscula(pt(d, { month: "long", year: "numeric" }));
/** "13 a 19 de dezembro de 2026"; mostra os dois meses ou anos quando a semana vira. */
export function tituloSemana(dias: Date[]) {
  const [a, b] = [dias[0], dias[6]];
  const fim = pt(b, { day: "numeric", month: "long", year: "numeric" });
  if (a.getFullYear() !== b.getFullYear()) return `${pt(a, { day: "numeric", month: "long", year: "numeric" })} a ${fim}`;
  return a.getMonth() === b.getMonth() ? `${a.getDate()} a ${fim}` : `${pt(a, { day: "numeric", month: "long" })} a ${fim}`;
}
export const mesCurto = (d: Date) => pt(d, { month: "short" }).replace(".", "");
/** "30 de dez" */
export const diaCurto = (d: Date) => pt(d, { day: "numeric", month: "short" }).replace(".", "");
/** "qui, 17 de dez" */
export const diaDaSemanaCurto = (d: Date) => `${pt(d, { weekday: "short" }).replace(".", "")}, ${diaCurto(d)}`;

/** "14:00 – 15:00"; diz o dia quando a reunião passa da meia-noite. */
export function horario(it: Item) {
  if (!it.fim) return hora(it.inicio);
  const outroDia = chaveDia(it.fim) !== chaveDia(it.inicio);
  return `${hora(it.inicio)} – ${hora(it.fim)}${outroDia ? ` (${diaCurto(it.fim)})` : ""}`;
}
/** Horário no bloco da grade: no dia seguinte ao que começou, mostra até quando vai. */
export function horarioNoDia(it: Item, dia: Date) {
  if (chaveDia(it.inicio) === chaveDia(dia)) return hora(it.inicio);
  return it.fim && it.fim < somaDias(dia, 1) ? `até ${hora(it.fim)}` : "dia todo";
}
/** "Google Meet · você organiza" */
export function meta(it: Item) {
  return [it.plataforma, it.evento?.organizerSelf && "você organiza", it.evento?.externalGuests && "convidados de fora", it.enviadoPorVoce && "enviado por você"].filter(Boolean).join(" · ");
}
export const contagem = (n: number, passado: boolean) => `${n} ${n === 1 ? "reunião" : "reuniões"} ${passado ? "com o robô" : "com link"}`;
