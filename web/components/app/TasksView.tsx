"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { api } from "@/lib/api";
import { nomeCsvTarefas, prazoCsv, tarefasCsv } from "@/lib/csv";
import { clock, initials } from "@/lib/format";
import { avisoLote, emLote } from "@/lib/lote";
import { useLoad } from "@/lib/useLoad";
import type { Scope, Task } from "@/lib/types";
import { useApp } from "./AppProvider";
import { DownloadIcon, SearchIcon } from "./icons";
import { Button, Card, EmptyState, Notice, PageHeader, Select, SkeletonRows, buttonClass } from "./ui";

type F = "abertas" | "concluidas" | "todas";
type Group = "Atrasadas" | "Esta semana" | "Depois" | "Sem prazo";
const GROUPS: Group[] = ["Atrasadas", "Esta semana", "Depois", "Sem prazo"];
const COLS = "md:grid-cols-[minmax(0,1fr)_190px_110px_240px]";

const startOfDay = (d: Date) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();

/**
 * O prazo chega como texto livre ("Sexta", "hoje", "2026-12-10"). Datas ISO são comparadas com hoje;
 * palavras de calendário viram "Esta semana"; o resto vai para "Depois".
 */
function group(t: Task): Group {
  if (!t.due) return "Sem prazo";
  if (/atrasad/i.test(t.due)) return "Atrasadas";
  const iso = /^(\d{4})-(\d{2})-(\d{2})/.exec(t.due);
  if (iso && !t.done) {
    const diff = Math.round((new Date(+iso[1], +iso[2] - 1, +iso[3]).getTime() - startOfDay(new Date())) / 86400000);
    return diff < 0 ? "Atrasadas" : diff <= 7 ? "Esta semana" : "Depois";
  }
  return /^(hoje|amanhã|esta semana|sexta|segunda|terça|quarta|quinta|sábado|domingo)/i.test(t.due) ? "Esta semana" : "Depois";
}

export function TasksView() {
  const { tick, bump, toast } = useApp();
  const [f, setF] = useState<F>("abertas");
  const [q, setQ] = useState("");
  const [who, setWho] = useState("");
  const [scope, setScope] = useState<Scope>("minhas");
  // O seletor de escopo (Minhas | uma equipe) só aparece para quem tem equipes, como em Reuniões.
  const teams = useLoad(() => api.listTeams(), `equipes|${tick}`);
  const teamList = teams.data ?? [];
  const { data, loading, error, reload, setData } = useLoad(() => api.listTasks(undefined, scope), `tarefas|${scope}|${tick}`);

  // Na visão de equipe as tarefas são só leitura: a API só deixa marcar tarefas das reuniões da própria pessoa.
  const readOnly = scope !== "minhas";

  // Seleção em lote (só nas próprias tarefas abertas): marca várias como feitas de uma vez.
  const [selecting, setSelecting] = useState(false);
  const [sel, setSel] = useState<Set<string>>(() => new Set());
  const [busy, setBusy] = useState(false);
  const allBox = useRef<HTMLInputElement>(null);

  function stopSelecting() {
    setSelecting(false);
    setSel(new Set());
  }

  async function toggle(t: Task) {
    if (readOnly) return;
    setData((d) => d?.map((x) => (x.id === t.id ? { ...x, done: !t.done } : x)));
    try {
      await api.setTaskDone(t.id, !t.done);
      bump();
    } catch {
      setData((d) => d?.map((x) => (x.id === t.id ? { ...x, done: t.done } : x)));
      toast({ text: "Não foi possível atualizar a tarefa.", tone: "err" });
    }
  }

  const all = data ?? [];
  const owners = [...new Set(all.map((t) => t.owner).filter((o): o is string => !!o))].sort((a, b) => a.localeCompare(b, "pt-BR"));
  const term = q.trim().toLowerCase();
  const base = all.filter((t) => (!term || t.text.toLowerCase().includes(term) || t.meetingTitle.toLowerCase().includes(term)) && (!who || t.owner === who));
  const shown = base.filter((t) => f === "todas" || (f === "concluidas" ? t.done : !t.done));
  const items: { id: F; label: string }[] = [
    { id: "abertas", label: `Abertas ${all.filter((t) => !t.done).length}` },
    { id: "concluidas", label: `Concluídas ${all.filter((t) => t.done).length}` },
    { id: "todas", label: `Todas ${all.length}` },
  ];
  const groups = GROUPS.map((g) => [g, shown.filter((t) => group(t) === g)] as const).filter(([, l]) => l.length);
  const openCount = all.filter((t) => !t.done).length;
  // Só conta o que está na tela: trocar filtro ou busca não marca tarefas escondidas.
  const visibleOpen = groups.flatMap(([, l]) => l).filter((t) => !t.done);
  const chosen = visibleOpen.filter((t) => sel.has(t.id));
  const allChosen = visibleOpen.length > 0 && chosen.length === visibleOpen.length;
  useEffect(() => {
    if (allBox.current) allBox.current.indeterminate = chosen.length > 0 && !allChosen;
  });

  function pick(id: string) {
    setSel((s) => {
      const n = new Set(s);
      if (n.has(id)) n.delete(id);
      else n.add(id);
      return n;
    });
  }

  async function markChosen() {
    const ids = chosen.map((t) => t.id);
    if (!ids.length || busy) return;
    setBusy(true);
    const { ok, falhas } = await emLote(ids, (id) => api.setTaskDone(id, true));
    setBusy(false);
    const feitas = new Set(ok);
    if (ok.length) {
      setData((d) => d?.map((x) => (feitas.has(x.id) ? { ...x, done: true } : x)));
      bump();
    }
    toast({ text: avisoLote(ok.length, falhas.length), tone: falhas.length ? "err" : "ok" });
    if (falhas.length) setSel(new Set(falhas));
    else stopSelecting();
  }

  /** Baixa as tarefas da lista na tela (com os filtros e na mesma ordem dos grupos), gerado no navegador. */
  function exportCsv() {
    const lista = groups.flatMap(([, l]) => l);
    const url = URL.createObjectURL(new Blob([tarefasCsv(lista)], { type: "text/csv;charset=utf-8" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = nomeCsvTarefas();
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  return (
    <div>
      <PageHeader title="Tarefas" sub={data ? `${openCount} abertas` : undefined} />
      {teamList.length > 0 && (
        <div role="group" aria-label="Escopo" className="mb-3 flex w-fit flex-wrap gap-0.5 rounded-md border border-track bg-white p-0.5">
          {([["minhas", "Minhas"], ...teamList.map((t) => [`equipe:${t.id}`, t.name])] as [Scope, string][]).map(([id, label]) => (
            <button key={id} type="button" aria-pressed={scope === id} onClick={() => { setScope(id); setWho(""); stopSelecting(); }} className={cx("h-7 rounded px-3 text-[13px]", scope === id ? "bg-azul-soft font-semibold text-azul" : "font-medium text-ink-2 hover:bg-sand")}>{label}</button>
          ))}
        </div>
      )}
      {error && !data && <Notice tone="error">Não foi possível carregar as tarefas. <button className="font-semibold underline" onClick={reload}>Tentar de novo</button></Notice>}
      {loading && !data && <Card className="overflow-hidden"><SkeletonRows rows={6} label="Carregando tarefas" /></Card>}
      {data && all.length === 0 && scope !== "minhas" && (
        <EmptyState title="Nenhuma tarefa nesta equipe" text="As tarefas das reuniões compartilhadas com a equipe aparecem aqui." />
      )}
      {data && all.length === 0 && scope === "minhas" && (
        <EmptyState title="Nenhuma tarefa por aqui" text="As tarefas aparecem sozinhas quando a Ouvira encontra combinados na conversa, como “eu envio a ata até amanhã”. Você também pode adicionar tarefas à mão, dentro de cada reunião.">
          <Link href="/app/" className={buttonClass("primary", "lg")}>Ver as reuniões</Link>
        </EmptyState>
      )}
      {data && all.length > 0 && (
        <>
          <div className="mb-3 flex flex-wrap items-center gap-x-1 gap-y-2">
            <div role="group" aria-label="Filtrar tarefas" className="flex flex-wrap gap-0.5">
              {items.map((it) => (
                <button key={it.id} type="button" aria-pressed={f === it.id} onClick={() => setF(it.id)} className={cx("h-[30px] rounded-md px-3 text-[13px] transition-colors", f === it.id ? "bg-azul-soft font-semibold text-azul" : "font-medium text-ink-2 hover:bg-sand")}>{it.label}</button>
              ))}
            </div>
            <div className="ml-auto flex flex-wrap items-center gap-2">
              <div className="relative">
                <SearchIcon className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-mute" />
                <input value={q} onChange={(e) => setQ(e.target.value)} type="search" placeholder="Buscar tarefas" aria-label="Buscar tarefas" className="h-8 w-44 rounded-md border border-track bg-white pl-8 pr-2 text-[13px] focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft" />
              </div>
              <Select value={who} onChange={setWho} label="Responsável" items={[{ id: "", label: "Responsável: todos" }, ...owners.map((o) => ({ id: o, label: o }))]} />
              {!readOnly && !selecting && (
                <Button variant="secondary" size="sm" onClick={() => setSelecting(true)} disabled={visibleOpen.length === 0} title="Escolher várias tarefas abertas para marcar como feitas">
                  Selecionar
                </Button>
              )}
              <Button variant="secondary" size="sm" onClick={exportCsv} disabled={groups.length === 0} title="Baixa as tarefas desta lista, com os filtros aplicados">
                <DownloadIcon className="size-4" /> Exportar CSV
              </Button>
            </div>
          </div>
          {selecting && (
            <div role="region" aria-label="Ações nas tarefas selecionadas" className="mb-3 flex flex-wrap items-center gap-x-4 gap-y-2 rounded-lg border border-azul-soft bg-azul-soft/40 px-4 py-2">
              <label className="flex items-center gap-2 text-[13px] font-medium">
                <input ref={allBox} type="checkbox" checked={allChosen} disabled={busy || visibleOpen.length === 0} onChange={() => setSel(allChosen ? new Set() : new Set(visibleOpen.map((t) => t.id)))} className="size-3.5 accent-azul" />
                Selecionar todas ({visibleOpen.length})
              </label>
              <span aria-live="polite" className="text-[13px] text-ink-2">{chosen.length === 1 ? "1 selecionada" : `${chosen.length} selecionadas`}</span>
              <div className="ml-auto flex items-center gap-2">
                <Button variant="secondary" size="sm" onClick={stopSelecting} disabled={busy}>Cancelar</Button>
                <Button size="sm" onClick={() => void markChosen()} disabled={busy || chosen.length === 0}>
                  {busy ? "Marcando…" : `Marcar como feitas (${chosen.length})`}
                </Button>
              </div>
            </div>
          )}
          {groups.length === 0 ? (
            <EmptyState marca={false} title={term ? `Nenhuma tarefa com “${q.trim()}”` : "Nenhuma tarefa neste filtro"} text={term ? "Tente outra palavra ou limpe a busca." : "Troque o filtro acima para ver as outras."} />
          ) : (
            <Card className="overflow-hidden">
              <div className={cx("hidden h-9 items-center gap-4 border-b border-line bg-bg px-4 text-[12px] font-semibold tracking-[0.02em] text-mute md:grid", COLS)}>
                <span className="pl-7">Tarefa</span><span>Responsável</span><span>Prazo</span><span>Origem</span>
              </div>
              {groups.map(([g, list]) => (
                <section key={g} aria-label={g}>
                  <h2 className="flex h-8 items-center gap-2 border-b border-line bg-bg/60 px-4 text-[12px] font-semibold" style={g === "Atrasadas" ? { color: "var(--color-err)" } : undefined}>
                    {g} <span className="font-medium text-mute">{list.length}</span>
                  </h2>
                  <ul>
                    {list.map((t) => (
                      <li key={t.id} className={cx("grid min-h-12 grid-cols-1 items-center gap-x-4 gap-y-1 border-b border-line px-4 py-2.5 last:border-b-0", COLS)}>
                        <div className="flex items-start gap-3">
                          {selecting ? (
                            <input type="checkbox" checked={!t.done && sel.has(t.id)} disabled={t.done || busy} onChange={() => pick(t.id)} aria-label={t.done ? `${t.text} (já concluída)` : `Selecionar: ${t.text}`} className="mt-0.5 size-3.5 shrink-0 accent-azul disabled:cursor-not-allowed disabled:opacity-60" />
                          ) : (
                            <input type="checkbox" checked={t.done} disabled={readOnly} onChange={() => void toggle(t)} aria-label={readOnly ? `${t.text} (só quem gravou a reunião marca a tarefa)` : `Concluir: ${t.text}`} title={readOnly ? "Só quem gravou a reunião marca a tarefa" : undefined} className="mt-0.5 size-3.5 shrink-0 accent-azul disabled:cursor-not-allowed disabled:opacity-60" />
                          )}
                          <p className={cx("text-[14px] font-medium leading-[19px]", t.done && "text-mute line-through")}>{t.text}</p>
                        </div>
                        <span className="flex items-center gap-2 pl-[26px] text-[13px] text-ink-2 md:pl-0">
                          {t.owner ? <><Avatar letter={initials(t.owner)} speaker={Math.abs([...t.owner].reduce((a, c) => a + c.charCodeAt(0), 0)) % 6} size={22} /> <span className="truncate">{t.owner}</span></> : <span className="text-mute">Sem responsável</span>}
                        </span>
                        <span className={cx("pl-[26px] text-[13px] md:pl-0", g === "Atrasadas" ? "font-medium text-err" : "text-ink-2")}>{prazoCsv(t.due) || "–"}</span>
                        <Link href={`/app/reuniao/?id=${encodeURIComponent(t.meetingId)}&t=${t.startSec}`} className="truncate pl-[26px] text-[13px] text-azul-2 hover:underline md:pl-0">
                          {t.meetingTitle} · {clock(t.startSec)}
                        </Link>
                      </li>
                    ))}
                  </ul>
                </section>
              ))}
            </Card>
          )}
        </>
      )}
    </div>
  );
}
