/**
 * Filtros da lista de reuniões no endereço (/app/?q=&status=&escopo=&periodo=&ordem=), para recarregar
 * ou voltar de uma reunião sem perder a lista e para poder mandar o link. Valor inválido vira o padrão.
 * Sem imports, para os testes em scripts/ rodarem direto no Node.
 */

export type FiltrosReunioes = {
  q: string;
  status: "" | "LIVE" | "QUEUED" | "PROCESSING" | "DONE" | "FAILED";
  scope: "minhas" | `equipe:${string}`;
  period: 0 | 7 | 30;
  sort: "data" | "titulo" | "duracao";
};

export const FILTROS_PADRAO: FiltrosReunioes = { q: "", status: "", scope: "minhas", period: 0, sort: "data" };

const STATUS = ["LIVE", "QUEUED", "PROCESSING", "DONE", "FAILED"] as const;
const ORDENS = ["data", "titulo", "duracao"] as const;

type Params = { get(nome: string): string | null };

export function lerFiltros(p: Params): FiltrosReunioes {
  const status = p.get("status") ?? "";
  const escopo = p.get("escopo") ?? "";
  const periodo = Number(p.get("periodo"));
  const ordem = p.get("ordem") ?? "";
  return {
    q: (p.get("q") ?? "").slice(0, 200),
    status: (STATUS as readonly string[]).includes(status) ? (status as FiltrosReunioes["status"]) : "",
    scope: /^equipe:[\w-]{1,64}$/.test(escopo) ? (escopo as `equipe:${string}`) : "minhas",
    period: periodo === 7 || periodo === 30 ? periodo : 0,
    sort: (ORDENS as readonly string[]).includes(ordem) ? (ordem as FiltrosReunioes["sort"]) : "data",
  };
}

/** Query string sem o "?", só com o que foge do padrão (a lista sem filtro fica em /app/). */
export function montarFiltros(f: FiltrosReunioes): string {
  const p = new URLSearchParams();
  const q = f.q.trim();
  if (q) p.set("q", q);
  if (f.status) p.set("status", f.status);
  if (f.scope !== "minhas") p.set("escopo", f.scope);
  if (f.period) p.set("periodo", String(f.period));
  if (f.sort !== "data") p.set("ordem", f.sort);
  return p.toString();
}
