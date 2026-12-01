"use client";

import Link from "next/link";
import { useState } from "react";
import { cx } from "@/components/ui/primitives";
import { api } from "@/lib/api";
import { clock } from "@/lib/format";
import { useLoad } from "@/lib/useLoad";
import type { Task } from "@/lib/types";
import { useApp } from "./AppProvider";
import { ClockIcon, SearchIcon } from "./icons";
import { BrandMark, Chips, EmptyState, Notice, PageHeader, Skeleton } from "./ui";

type F = "abertas" | "concluidas" | "minhas";

function group(t: Task) {
  if (!t.due) return "Sem prazo";
  return /^(hoje|amanhã|esta semana|sexta|segunda|terça|quarta|quinta)/i.test(t.due) ? "Esta semana" : "Mais adiante";
}

export function TasksView() {
  const { me, tick, bump, toast } = useApp();
  const [f, setF] = useState<F>("abertas");
  const [q, setQ] = useState("");
  const { data, loading, error, reload, setData } = useLoad(() => api.listTasks(), `tarefas|${tick}`);

  async function toggle(t: Task) {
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
  const mine = (t: Task) => !!me?.name && !!t.owner && t.owner.split(" ")[0] === me.name.split(" ")[0];
  const term = q.trim().toLowerCase();
  const base = all.filter((t) => !term || t.text.toLowerCase().includes(term) || t.meetingTitle.toLowerCase().includes(term));
  const shown = base.filter((t) => (f === "concluidas" ? t.done : !t.done) && (f !== "minhas" || mine(t)));
  const items: { id: F; label: string }[] = [
    { id: "abertas", label: `Abertas · ${all.filter((t) => !t.done).length}` },
    { id: "concluidas", label: `Concluídas · ${all.filter((t) => t.done).length}` },
    { id: "minhas", label: `Só as minhas · ${all.filter((t) => !t.done && mine(t)).length}` },
  ];
  const groups = ["Esta semana", "Mais adiante", "Sem prazo"].map((g) => [g, shown.filter((t) => group(t) === g)] as const).filter(([, l]) => l.length);

  return (
    <div>
      <PageHeader title="Todas as tarefas" sub="Reunidas de todas as suas reuniões. Marque como feita e a reunião de origem é atualizada." />
      {error && !data && <Notice tone="error">Não foi possível carregar as tarefas. <button className="font-bold underline" onClick={reload}>Tentar de novo</button></Notice>}
      {loading && !data && <Skeleton className="h-64" />}
      {data && all.length === 0 && (
        <EmptyState title="Nenhuma tarefa por aqui" text="As tarefas aparecem sozinhas quando a Ouvira encontra combinados na conversa, como “eu envio a ata até amanhã”.">
          <Link href="/app/" className="inline-flex h-11 items-center rounded-full bg-terra px-6 font-bold text-white">Ver minhas reuniões</Link>
          <p className="text-[13px] text-mute">Você também pode adicionar tarefas à mão, dentro de cada reunião.</p>
        </EmptyState>
      )}
      {data && all.length > 0 && (
        <>
          <div className="relative mb-4">
            <SearchIcon className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-dot" />
            <input value={q} onChange={(e) => setQ(e.target.value)} type="search" placeholder="Buscar tarefas" aria-label="Buscar tarefas" className="h-12 w-full rounded-full border border-line bg-white pl-12 pr-5 text-[16px] placeholder:text-dot focus:border-terra focus:outline-none focus:ring-4 focus:ring-terra-soft" />
          </div>
          <Chips label="Filtrar tarefas" items={items} value={f} onChange={setF} />
          {groups.length === 0 && (
            <div className="mt-6 rounded-[24px] border border-dashed border-line bg-white/60 px-6 py-12 text-center">
              <BrandMark size={96} className="opacity-90" />
              <p className="mt-4 text-[17px] font-bold">{term ? `Nenhuma tarefa com “${q.trim()}”` : "Nenhuma tarefa neste filtro"}</p>
              <p className="mt-1 text-[14px] text-ink-2">{term ? "Tente outra palavra ou limpe a busca." : "Troque o filtro acima para ver as outras."}</p>
            </div>
          )}
          {groups.map(([g, list]) => (
            <section key={g} className="mt-7" aria-label={g}>
              <h2 className="mb-3 text-[12px] font-bold uppercase tracking-[0.1em] text-mute">{g} · {list.length}</h2>
              <ul className="flex flex-col gap-3">
                {list.map((t) => (
                  <li key={t.id} className="flex items-start gap-4 rounded-[20px] border border-line bg-white p-4 shadow-soft">
                    <input type="checkbox" checked={t.done} onChange={() => void toggle(t)} aria-label={`Concluir: ${t.text}`} className="mt-1 size-5 shrink-0 accent-[#C2410C]" />
                    <div className="min-w-0 flex-1">
                      <p className={cx("text-[16px] font-semibold", t.done && "text-mute line-through")}>{t.text}</p>
                      <Link href={`/app/reuniao/?id=${encodeURIComponent(t.meetingId)}&t=${t.startSec}`} className="mt-1 inline-flex items-center gap-1.5 text-[13px] font-semibold text-terra-dark hover:underline">
                        <ClockIcon className="size-3.5" /> {t.meetingTitle} · {clock(t.startSec)}
                      </Link>
                    </div>
                    {t.due && <span className="shrink-0 rounded-full border border-line bg-bg px-3 py-1 text-[12px] font-bold">{t.due}</span>}
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </>
      )}
    </div>
  );
}
