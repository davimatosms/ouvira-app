"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { ApiError, IS_DEMO, api } from "@/lib/api";
import { EXTENSION_URL } from "@/lib/extension";
import { duration, plural, sourceLabel, when } from "@/lib/format";
import { lerFiltros, montarFiltros } from "@/lib/filtrosReunioes";
import { FREE_LIMIT_TEXT } from "@/lib/plans";
import { juntarPaginas } from "@/lib/paginas";
import { partesDestacadas, recortarTrecho } from "@/lib/trechoBusca";
import { useLoad } from "@/lib/useLoad";
import type { MeetingSummary, Scope, Status } from "@/lib/types";
import { TeamInvitesList } from "./AccountExtras";
import { useApp } from "./AppProvider";
import { ChevronIcon, MicIcon, SearchIcon, UploadIcon } from "./icons";
import { Button, Card, EmptyState, Notice, PageHeader, Select, SkeletonRows, StatusBadge, buttonClass } from "./ui";
import { SEM_EXTENSAO, useMedia } from "./useMedia";

const FILTERS: { id: Status | ""; label: string }[] = [
  { id: "", label: "Todas" },
  { id: "DONE", label: "Prontas" },
  { id: "PROCESSING", label: "Processando" },
  { id: "QUEUED", label: "Na fila" },
  { id: "FAILED", label: "Falhas" },
];
const PERIODS = [
  { id: 0, label: "Período: tudo" },
  { id: 7, label: "Período: 7 dias" },
  { id: 30, label: "Período: 30 dias" },
];
const SORTS = [
  { id: "data", label: "Ordenar: data" },
  { id: "titulo", label: "Ordenar: título" },
  { id: "duracao", label: "Ordenar: duração" },
] as const;
type Sort = (typeof SORTS)[number]["id"];
const PAGE = 12;
const LETTERS = "ABCDEF";
/** Colunas da tabela no desktop: título, data, duração, falantes, status e seta. */
const COLS = "md:grid-cols-[minmax(0,1fr)_150px_80px_110px_136px_20px]";

/** Avatares dos falantes (a lista só traz a contagem, então usamos letras). */
function SpeakerAvatars({ count }: { count: number }) {
  const n = Math.min(count, 4);
  return (
    <span className="flex items-center" aria-label={plural(count, "falante", "falantes")}>
      <span className="flex -space-x-1.5" aria-hidden>
        {Array.from({ length: n }, (_, i) => (
          <Avatar key={i} letter={LETTERS[i]} speaker={i % 6} size={24} className="text-[11px] font-semibold ring-[1.5px] ring-white" />
        ))}
      </span>
      {count > 4 && <span className="ml-1.5 text-[12px] font-medium text-mute">+{count - 4}</span>}
    </span>
  );
}

/** Trecho da busca com a palavra em <mark> (#263), sem HTML vindo de fora. */
function Highlight({ text, term }: { text: string; term: string }) {
  return (
    <>
      {partesDestacadas(recortarTrecho(text, term), term).map((p, k) =>
        p.destaque ? <mark key={k} className="rounded-sm bg-ceu px-0.5 font-semibold text-ink">{p.texto}</mark> : <span key={k}>{p.texto}</span>,
      )}
    </>
  );
}

export function MeetingsView() {
  const { openUpload, openRecord, tick, live } = useApp();
  const celular = useMedia(SEM_EXTENSAO);
  const router = useRouter();
  // Os filtros moram no endereço (?q=&status=&escopo=&periodo=&ordem=): recarregar ou voltar de uma reunião mantém a lista.
  const sp = useSearchParams();
  const url = sp.toString();
  const [init] = useState(() => lerFiltros(sp));
  const [q, setQ] = useState(init.q);
  const [term, setTerm] = useState(init.q.trim());
  const [status, setStatus] = useState<Status | "">(init.status);
  const [scopeSel, setScope] = useState<Scope>(init.scope);
  const [period, setPeriod] = useState<number>(init.period);
  const [sort, setSort] = useState<Sort>(init.sort);
  // O seletor de escopo (Minhas | uma equipe) só aparece para quem tem equipes; os convites pendentes aparecem no topo.
  const teams = useLoad(() => api.listTeams(), `equipes|${tick}`);
  const invites = useLoad(() => api.myTeamInvites(), `convites|${tick}`);
  const teamList = teams.data ?? [];
  // Equipe do endereço que a pessoa não tem (link antigo ou de outra pessoa): volta para "Minhas".
  const scope: Scope = scopeSel !== "minhas" && teams.data && !teamList.some((t) => `equipe:${t.id}` === scopeSel) ? "minhas" : scopeSel;
  const ours = montarFiltros({ q: term, status, scope, period: period === 7 || period === 30 ? period : 0, sort });

  // O endereço mudou por fora (busca do topo, voltar/avançar do navegador): a tela segue o endereço.
  const [prevUrl, setPrevUrl] = useState(url);
  if (url !== prevUrl) {
    setPrevUrl(url);
    if (url !== ours) {
      const f = lerFiltros(sp);
      setQ(f.q);
      setTerm(f.q.trim());
      setStatus(f.status);
      setScope(f.scope);
      setPeriod(f.period);
      setSort(f.sort);
    }
  }
  // E a tela muda o endereço sem empilhar histórico (a busca entra depois do atraso de 300 ms).
  useEffect(() => {
    if (ours === window.location.search.replace(/^\?/, "")) return;
    // Caminho fixo com a barra no fim, como a busca do topo (o site exporta /app/index.html).
    router.replace(ours ? `/app/?${ours}` : "/app/", { scroll: false });
  }, [ours, router]);
  const filterKey = `${term}|${status}|${scope}|${period}|${sort}`;
  const [pageAt, setPageAt] = useState({ key: filterKey, n: 0 });
  const page = pageAt.key === filterKey ? pageAt.n : 0;
  const setPage = (n: number) => setPageAt({ key: filterKey, n });

  useEffect(() => {
    const t = setTimeout(() => setTerm(q.trim()), 300);
    return () => clearTimeout(t);
  }, [q]);
  const first = useLoad(() => api.listMeetingsPage(term, status, scope), `${term}|${status}|${scope}|${tick}`);
  const { loading, error, reload } = first;
  // "Carregar mais": as páginas seguintes ficam guardadas por busca/situação/escopo; mudar um deles recomeça do início.
  const listKey = `${term}|${status}|${scope}`;
  const [more, setMore] = useState<{ key: string; items: MeetingSummary[]; next: string | null } | null>(null);
  const extra = more?.key === listKey ? more : null;
  const [moreState, setMoreState] = useState<{ key: string; busy: boolean; error: string }>({ key: "", busy: false, error: "" });
  const moreBusy = moreState.key === listKey && moreState.busy;
  const moreError = moreState.key === listKey ? moreState.error : "";
  const data = first.data ? juntarPaginas(first.data.items, extra?.items ?? []) : undefined;
  const nextCursor = extra ? extra.next : (first.data?.next ?? null);

  async function loadMore() {
    if (!nextCursor || !data || moreBusy) return;
    const key = listKey;
    setMoreState({ key, busy: true, error: "" });
    try {
      const page = await api.listMeetingsPage(term, status, scope, nextCursor);
      setMore({ key, items: data.concat(page.items), next: page.next });
      setMoreState({ key, busy: false, error: "" });
      // Na ordem por data, vai direto para a página que começa nas reuniões recém-carregadas.
      if (sort === "data" && !period && page.items.length) setPage(Math.floor(data.length / PAGE));
    } catch (e) {
      // Cursor que não vale mais (a reunião foi apagada): recomeça a lista do início.
      if (e instanceof ApiError && e.status === 400) {
        setMore(null);
        reload();
      }
      const msg = e instanceof ApiError && e.status === 400 ? "A lista mudou enquanto você navegava. Ela recomeçou do início." : e instanceof ApiError && e.status === 0 ? e.message : "Não foi possível carregar mais reuniões. Tente de novo.";
      setMoreState({ key, busy: false, error: msg });
    }
  }

  // Reuniões gravadas pela extensão aparecem sozinhas: recarrega a lista enquanto houver
  // alguma em andamento (rápido) e, de tempos em tempos, para achar as recém-criadas. Demo também.
  const active = data?.some((x) => x.status === "PROCESSING" || x.status === "QUEUED" || x.status === "LIVE");
  useEffect(() => {
    const iv = setInterval(() => { if (document.visibilityState === "visible") reload(); }, active ? (IS_DEMO ? 3000 : 5000) : 20000);
    return () => clearInterval(iv);
  }, [active, reload]);
  const rows: MeetingSummary[] | undefined = data?.map((x) => {
    const l = live[x.id];
    return l && (x.status === "PROCESSING" || x.status === "QUEUED") && (l.status === "PROCESSING" || l.status === "QUEUED") ? { ...x, status: l.status, step: l.step, progress: l.progress } : x;
  });

  const searching = term.length > 0;
  const empty = !loading && data?.length === 0;
  const totalEmpty = empty && !searching && !status && scope === "minhas";
  const queued = data?.filter((x) => x.status === "QUEUED").length ?? 0;

  const cutoff = period ? new Date().getTime() - period * 86400000 : 0;
  const shown = (rows ?? [])
    .filter((r) => !cutoff || new Date(r.createdAt).getTime() >= cutoff)
    .sort((a, b) => (sort === "titulo" ? a.title.localeCompare(b.title, "pt-BR") : sort === "duracao" ? b.durationSec - a.durationSec : new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()));
  const pages = Math.max(1, Math.ceil(shown.length / PAGE));
  const cur = Math.min(page, pages - 1);
  const slice = shown.slice(cur * PAGE, cur * PAGE + PAGE);

  return (
    <div>
      <PageHeader title="Reuniões" sub={data && !loading ? (nextCursor ? `${data.length} carregadas` : `${data.length} no total`) : undefined} />
      <TeamInvitesList invites={invites.data ?? []} onDone={() => { invites.reload(); teams.reload(); reload(); }} className="mb-4 flex flex-col gap-2" />

      {!totalEmpty && (
        <div className="mb-3 flex flex-wrap items-center gap-x-1 gap-y-2">
          {teamList.length > 0 && (
            <div role="group" aria-label="Escopo" className="mr-3 flex flex-wrap gap-0.5 rounded-md border border-track bg-white p-0.5">
              {([["minhas", "Minhas"], ...teamList.map((t) => [`equipe:${t.id}`, t.name])] as [Scope, string][]).map(([id, label]) => (
                <button key={id} type="button" aria-pressed={scope === id} onClick={() => setScope(id)} className={cx("h-7 rounded px-3 text-[13px]", scope === id ? "bg-azul-soft font-semibold text-azul" : "font-medium text-ink-2 hover:bg-sand")}>{label}</button>
              ))}
            </div>
          )}
          <div role="group" aria-label="Filtrar por situação" className="flex flex-wrap gap-0.5">
            {FILTERS.map((f) => (
              <button key={f.id} type="button" aria-pressed={status === f.id} onClick={() => setStatus(f.id)} className={cx("h-[30px] rounded-md px-3 text-[13px] transition-colors", status === f.id ? "bg-azul-soft font-semibold text-azul" : "font-medium text-ink-2 hover:bg-sand")}>{f.label}</button>
            ))}
          </div>
          <div className="ml-auto flex flex-wrap items-center gap-2">
            <div className="relative sm:hidden">
              <SearchIcon className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-mute" />
              <input data-atalho-busca value={q} onChange={(e) => setQ(e.target.value)} onKeyDown={(e) => { if (e.key === "Escape") e.currentTarget.blur(); }} type="search" placeholder="Buscar" aria-label="Buscar nas reuniões" className="h-8 w-36 rounded-md border border-track bg-white pl-8 pr-2 text-[13px] focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft" />
            </div>
            <Select value={period} onChange={setPeriod} items={PERIODS} label="Período" />
            <Select value={sort} onChange={setSort} items={[...SORTS]} label="Ordenar" />
          </div>
        </div>
      )}

      {queued > 0 && (
        <Notice tone="warn" className="mb-3">
          {plural(queued, "reunião na fila", "reuniões na fila")}. {queued === 1 ? "Ela sai sozinha" : "Elas saem sozinhas"}, sem reenviar nada; abra a reunião para ver a previsão.
        </Notice>
      )}
      {error && !data && <Notice tone="error" className="mb-3">Não foi possível carregar suas reuniões. <button className="font-semibold underline" onClick={reload}>Tentar de novo</button></Notice>}

      {searching && !loading && !empty && (
        <p className="mb-3 text-[13px] text-ink-2">{plural(data?.length ?? 0, "reunião", "reuniões")} com “{term}”. A busca olha títulos, transcrições, decisões e tarefas.</p>
      )}

      {loading && !data && (
        <Card className="overflow-hidden">
          <SkeletonRows rows={6} label="Carregando reuniões" />
        </Card>
      )}

      {totalEmpty && (
        EXTENSION_URL && !celular ? (
        <EmptyState title="Nenhuma reunião ainda" text="As reuniões gravadas com a extensão da Ouvira aparecem aqui sozinhas: ao parar a gravação, a Ouvira transcreve, separa quem falou e resume. Você pode ouvir a reunião de novo quando quiser.">
          <Button size="lg" onClick={openRecord}><MicIcon className="size-4" /> Gravar reunião</Button>
          <Link href="/app/conta/" className={buttonClass("secondary", "lg")}>Ver meu uso</Link>
          <button type="button" onClick={openUpload} className="mt-2 w-full text-[12px] text-mute underline hover:text-ink-2">Importar arquivo de áudio</button>
          <p className="w-full text-[12px] text-mute">Importar aceita MP3, M4A, WAV, WEBM, OGG e MP4, até 500 MB e 2 horas por arquivo · no plano Grátis, {FREE_LIMIT_TEXT}.</p>
        </EmptyState>
        ) : (
        <EmptyState title="Nenhuma reunião ainda" text={`Importe o áudio de uma reunião ou chame o assistente, e a Ouvira transcreve, separa quem falou e resume.${EXTENSION_URL ? "" : " A extensão do Chrome, que grava sem você enviar nada, chega em breve."}`}>
          <Button size="lg" onClick={openUpload}><UploadIcon className="size-4" /> Importar arquivo de áudio</Button>
          <Button variant="secondary" size="lg" onClick={openRecord}><MicIcon className="size-4" /> Gravar reunião</Button>
          <p className="w-full text-[12px] text-mute">Importar aceita MP3, M4A, WAV, WEBM, OGG e MP4, até 500 MB e 2 horas por arquivo · no plano Grátis, {FREE_LIMIT_TEXT}.</p>
        </EmptyState>
        )
      )}
      {empty && !totalEmpty && (
        <EmptyState marca={false} title={searching ? `Nenhum resultado para “${term}”` : "Nada por aqui"} text={searching ? "Confira a ortografia ou tente uma palavra mais curta. A busca olha títulos, transcrições, decisões e tarefas." : "Nenhuma reunião com esses filtros."}>
          <Button variant="secondary" onClick={() => { setQ(""); setStatus(""); setScope("minhas"); }}>{searching ? "Limpar busca" : "Ver todas"}</Button>
        </EmptyState>
      )}

      {rows && rows.length > 0 && (
        <Card className="overflow-hidden">
          <div role="row" className={cx("hidden h-9 items-center gap-4 border-b border-line bg-bg px-4 text-[12px] font-semibold tracking-[0.02em] text-mute md:grid", COLS)}>
            <span>Título</span><span>Data</span><span>Duração</span><span>Falantes</span><span>Status</span><span />
          </div>
          {slice.length === 0 && <p className="px-4 py-10 text-center text-[13px] text-mute">Nenhuma reunião neste período.</p>}
          <ul>
            {slice.map((r) => (
              <li key={r.id} className="border-b border-line last:border-b-0">
                <Link href={`/app/reuniao/?id=${encodeURIComponent(r.id)}`} className={cx("group grid min-h-12 grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4 gap-y-1 px-4 py-2.5 transition-colors hover:bg-bg", COLS)}>
                  <div className="min-w-0">
                    <p className="truncate text-[14px] font-medium">{r.title}</p>
                    {r.ownerName && <p className="text-[12px] text-mute">{r.mine ? "Compartilhada por você" : `De ${r.ownerName}`}</p>}
                    {sourceLabel(r.source) && <p className="text-[12px] text-mute">{sourceLabel(r.source)}</p>}
                    <p className="text-[12px] text-mute md:hidden">{when(r.createdAt)} · {duration(r.durationSec)}</p>
                    {term && r.snippet && <p className="mt-0.5 line-clamp-2 text-[13px] text-ink-2"><Highlight text={r.snippet} term={term} /></p>}
                  </div>
                  <span className="hidden text-[13px] text-ink-2 md:block">{when(r.createdAt)}</span>
                  <span className="hidden text-[13px] tabular-nums text-ink-2 md:block">{duration(r.durationSec)}</span>
                  <span className="hidden md:block">{r.status === "DONE" && r.speakers > 0 ? <SpeakerAvatars count={r.speakers} /> : <span className="text-[13px] text-mute">–</span>}</span>
                  <span><StatusBadge status={r.status} /></span>
                  <ChevronIcon className="hidden size-4 text-dot transition-transform group-hover:translate-x-0.5 md:block" />
                </Link>
              </li>
            ))}
          </ul>
          <div className="flex min-h-11 flex-wrap items-center justify-between gap-2 border-t border-line px-4 py-2">
            <p className="text-[12px] text-mute" aria-live="polite">
              {shown.length ? `${cur * PAGE + 1}–${cur * PAGE + slice.length} de ${plural(shown.length, "reunião", "reuniões")}${nextCursor ? " carregadas" : ""}` : "0 reuniões"}
            </p>
            <div className="flex gap-2">
              {nextCursor && (
                <Button variant="secondary" size="sm" disabled={moreBusy} onClick={loadMore}>{moreBusy ? "Carregando…" : "Carregar mais"}</Button>
              )}
              <Button variant="secondary" size="sm" disabled={cur === 0} onClick={() => setPage(cur - 1)}>Anterior</Button>
              <Button variant="secondary" size="sm" disabled={cur >= pages - 1} onClick={() => setPage(cur + 1)}>Próxima</Button>
            </div>
          </div>
        </Card>
      )}
      {moreError && <Notice tone="error" className="mt-3">{moreError}</Notice>}
    </div>
  );
}
