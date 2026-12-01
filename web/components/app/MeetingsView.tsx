"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { IS_DEMO, api } from "@/lib/api";
import { duration, plural, when } from "@/lib/format";
import { useLoad } from "@/lib/useLoad";
import type { MeetingSummary, Status } from "@/lib/types";
import { useApp } from "./AppProvider";
import { ChevronIcon, MicIcon, SearchIcon } from "./icons";
import { Button, Chips, EmptyState, Notice, PageHeader, Skeleton, StatusBadge } from "./ui";

const FILTERS: { id: Status | ""; label: string }[] = [
  { id: "", label: "Todas" },
  { id: "DONE", label: "Prontas" },
  { id: "PROCESSING", label: "Processando" },
  { id: "QUEUED", label: "Na fila" },
  { id: "FAILED", label: "Com falha" },
];

const LETTERS = "ABCDEF";

/** Avatares dos falantes (a lista só traz a contagem, então usamos letras). */
function SpeakerAvatars({ count }: { count: number }) {
  const n = Math.min(count, 5);
  return (
    <span className="flex -space-x-1.5" aria-hidden>
      {Array.from({ length: n }, (_, i) => (
        <Avatar key={i} letter={LETTERS[i]} speaker={i % 6} size={28} className="text-[12px] ring-2 ring-white" />
      ))}
    </span>
  );
}

function Highlight({ text, term }: { text: string; term: string }) {
  if (!term) return <>{text}</>;
  const i = text.toLowerCase().indexOf(term.toLowerCase());
  if (i < 0) return <>{text}</>;
  const start = Math.max(0, i - 40);
  return (
    <>
      {start > 0 && "…"}
      {text.slice(start, i)}
      <strong className="font-bold text-terra-dark">{text.slice(i, i + term.length)}</strong>
      {text.slice(i + term.length, i + term.length + 80)}
    </>
  );
}

export function MeetingsView() {
  const { openUpload, tick, me, live } = useApp();
  const [q, setQ] = useState("");
  const [term, setTerm] = useState("");
  const [status, setStatus] = useState<Status | "">("");

  useEffect(() => {
    const t = setTimeout(() => setTerm(q.trim()), 300);
    return () => clearTimeout(t);
  }, [q]);

  const { data, loading, error, reload } = useLoad(() => api.listMeetings(term, status), `${term}|${status}|${tick}`);

  // Demo: atualiza o progresso por consulta. Real: o progresso chega pelo SSE (live).
  const active = IS_DEMO && data?.some((x) => x.status === "PROCESSING");
  useEffect(() => {
    if (!active) return;
    const iv = setInterval(reload, 3000);
    return () => clearInterval(iv);
  }, [active, reload]);
  const rows = data?.map((x) => {
    const l = live[x.id];
    return l && (x.status === "PROCESSING" || x.status === "QUEUED") && (l.status === "PROCESSING" || l.status === "QUEUED") ? { ...x, status: l.status, step: l.step, progress: l.progress } : x;
  });

  const searching = term.length > 0;
  const empty = !loading && data?.length === 0;
  const totalEmpty = empty && !searching && !status;
  const queued = data?.filter((x) => x.status === "QUEUED").length ?? 0;

  return (
    <div>
      <PageHeader title="Minhas reuniões" sub={me?.name ? `Olá, ${me.name.split(" ")[0]}. Aqui está tudo o que a Ouvira ouviu por você.` : undefined} action={<Button className="hidden lg:inline-flex" onClick={openUpload}>Enviar áudio</Button>} />

      {!totalEmpty && (
        <>
          <div className="relative mb-4">
            <SearchIcon className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-dot" />
            <input value={q} onChange={(e) => setQ(e.target.value)} type="search" placeholder="Buscar nas reuniões" aria-label="Buscar nas reuniões" className="h-12 w-full rounded-full border border-line bg-white pl-12 pr-5 text-[16px] placeholder:text-dot focus:border-terra focus:outline-none focus:ring-4 focus:ring-terra-soft" />
          </div>
          <Chips label="Filtrar por situação" items={FILTERS} value={status} onChange={setStatus} />
        </>
      )}

      {queued > 0 && (
        <Notice tone="warn" className="mt-5">
          {plural(queued, "reunião na fila", "reuniões na fila")}: a cota gratuita de transcrição de hoje acabou. Ela será processada amanhã cedo.
        </Notice>
      )}
      {error && !data && <Notice tone="error" className="mt-5">Não foi possível carregar suas reuniões. <button className="font-bold underline" onClick={reload}>Tentar de novo</button></Notice>}

      {searching && !loading && !empty && (
        <div className="mt-6">
          <p className="text-[18px] font-bold">{plural(data?.length ?? 0, "reunião", "reuniões")} com “{term}”</p>
          <p className="text-[14px] text-mute">A busca olha títulos, transcrições, decisões e tarefas.</p>
        </div>
      )}

      {loading && !data && (
        <div className="mt-6 flex flex-col gap-3">
          {[0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-[88px]" />)}
        </div>
      )}

      {totalEmpty && (
        <EmptyState title="Nenhuma reunião ainda" text="Envie seu primeiro áudio e a Ouvira transcreve, separa quem falou e resume. O áudio é apagado depois.">
          <Button size="lg" onClick={openUpload}>Enviar seu primeiro áudio</Button>
          <p className="text-[13px] text-mute">Aceitamos MP3, WAV, M4A e MP4 · até 2 horas por reunião · 10 horas por mês grátis</p>
        </EmptyState>
      )}
      {empty && !totalEmpty && (
        <EmptyState marca={searching} title={searching ? `Nenhum resultado para “${term}”` : "Nada por aqui"} text={searching ? "Confira a ortografia ou tente uma palavra mais curta. A busca olha títulos, transcrições, decisões e tarefas." : "Nenhuma reunião com essa situação."}>
          <Button variant="secondary" onClick={() => { setQ(""); setStatus(""); }}>{searching ? "Limpar busca" : "Ver todas"}</Button>
        </EmptyState>
      )}

      {rows && rows.length > 0 && (
        <>
          {!searching && <p className="mb-3 mt-7 text-[12px] font-bold uppercase tracking-[0.1em] text-mute">Recentes</p>}
          <ul className={cx("flex flex-col gap-3", searching && "mt-5")}>
            {rows.map((r) => (
              <li key={r.id}>
                <Link href={`/app/reuniao/?id=${encodeURIComponent(r.id)}`} className="group flex items-start gap-3.5 rounded-[20px] border border-line bg-white p-3.5 shadow-soft transition-[transform,box-shadow] duration-300 hover:-translate-y-0.5 hover:shadow-card sm:items-center sm:gap-4 sm:p-4">
                  <span aria-hidden className="grid size-10 shrink-0 place-items-center rounded-xl bg-terra-soft text-terra"><MicIcon className="size-5" /></span>
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-[15px] font-bold tracking-[-0.01em] sm:text-[17px]">{r.title}</p>
                    <p className="mt-0.5 text-[12px] text-mute sm:mt-1 sm:text-[14px]">
                      {when(r.createdAt)} · {duration(r.durationSec)}
                      {r.status === "DONE" && r.speakers > 0 && <span className="hidden sm:inline"> · {plural(r.speakers, "falante", "falantes")}</span>}
                    </p>
                    {r.snippet && <p className="mt-1.5 line-clamp-2 text-[14px] text-ink-2"><Highlight text={r.snippet} term={term} /></p>}
                    <div className="mt-2 flex items-center justify-between gap-3 sm:hidden">
                      <StatusBadge status={r.status} />
                      {r.status === "DONE" && r.speakers > 0 && <SpeakerAvatars count={r.speakers} />}
                    </div>
                  </div>
                  {r.status === "DONE" && r.speakers > 0 && <span className="hidden sm:block"><SpeakerAvatars count={r.speakers} /></span>}
                  <span className="hidden sm:block"><StatusBadge status={r.status} /></span>
                  <ChevronIcon className="mt-2.5 size-5 shrink-0 text-dot transition-transform duration-300 group-hover:translate-x-0.5 sm:mt-0" />
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
