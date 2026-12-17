/**
 * Agenda (#422): reunião repetida vira uma linha só. Puro, sem imports, para os testes do Node.
 * O evento traz `seriesId` (Google: recurringEventId; Outlook: seriesMasterId); sem ele, a reunião fica sozinha.
 */
export type EventoSerie = { id: string; startsAt: string; seriesId?: string | null };

export type ItemAgenda<E extends EventoSerie> =
  | { tipo: "avulsa"; evento: E }
  | { tipo: "serie"; seriesId: string; proxima: E; datas: E[]; frequencia: string };

const DIA = 86400000;
const diaLocal = (iso: string) => {
  const d = new Date(iso);
  return Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / DIA;
};

/** Selo da série a partir das datas que a agenda trouxe: "Diária", "Dias úteis", "Semanal", "A cada 2 semanas" ou "Repete". */
export function frequenciaSerie(datas: string[]): string {
  const ord = [...datas].sort();
  if (ord.length < 2) return "Repete";
  const dias = ord.map(diaLocal);
  const passos = dias.slice(1).map((d, i) => d - dias[i]);
  const semana = ord.map((iso) => new Date(iso).getDay());
  const soUteis = semana.every((s) => s >= 1 && s <= 5);
  if (soUteis && passos.every((p) => p === 1 || p === 3) && passos.some((p) => p === 3)) return "Dias úteis";
  if (passos.every((p) => p === 1)) return "Diária";
  if (passos.every((p) => p === 7)) return "Semanal";
  if (passos.every((p) => p === 14)) return "A cada 2 semanas";
  return "Repete";
}

/** Agrupa por `seriesId`, na ordem da primeira data de cada linha. As datas de uma série ficam em ordem. */
export function agruparPorSerie<E extends EventoSerie>(eventos: E[]): ItemAgenda<E>[] {
  const ord = [...eventos].sort((a, b) => a.startsAt.localeCompare(b.startsAt));
  const itens: ItemAgenda<E>[] = [];
  const series = new Map<string, E[]>();
  for (const e of ord) {
    const sid = e.seriesId;
    if (!sid) {
      itens.push({ tipo: "avulsa", evento: e });
      continue;
    }
    const lista = series.get(sid);
    if (lista) {
      lista.push(e);
      continue;
    }
    const nova = [e];
    series.set(sid, nova);
    itens.push({ tipo: "serie", seriesId: sid, proxima: e, datas: nova, frequencia: "" });
  }
  return itens.map((it) => (it.tipo === "serie" ? { ...it, frequencia: frequenciaSerie(it.datas.map((d) => d.startsAt)) } : it));
}
