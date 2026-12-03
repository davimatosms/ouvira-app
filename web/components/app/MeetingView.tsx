"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { ApiError, IS_DEMO, api } from "@/lib/api";
import { FAILURES, FAILURE_STEPS, failureOf } from "@/lib/failures";
import { FEATURES } from "@/lib/features";
import { clock, duration, fullDate, initials, plural } from "@/lib/format";
import { SPEAKERS } from "@/lib/tokens";
import { useLoad } from "@/lib/useLoad";
import type { Meeting, Segment, Speaker, Task } from "@/lib/types";
import { useApp } from "./AppProvider";
import { AlertIcon, CheckIcon, ChevronIcon, ClockIcon, CloseIcon, CopyIcon, DownloadIcon, EditIcon, FlagIcon, MeetingsIcon, ShareIcon, TasksIcon, TrashIcon, UploadIcon } from "./icons";
import { ShareModal } from "./ShareModal";
import { LockIcon } from "@/components/ui/icons";
import { Button, EmptyState, BrandMark, Modal, Notice, ProgressBar, Skeleton, SoonBadge, Spinner, StatusBadge, inputClass } from "./ui";
import { STEPS } from "@/lib/demo";

type Tab = "resumo" | "transcricao" | "tarefas";
const TABS: { id: Tab; label: string }[] = [
  { id: "resumo", label: "Resumo" },
  { id: "transcricao", label: "Transcrição" },
  { id: "tarefas", label: "Tarefas" },
];

const spName = (s: Speaker | undefined, label: string) => (s && !/^SPEAKER_/.test(s.name) ? s.name : `Falante ${Number(label.slice(-2)) || ""}`.trim());

export function MeetingView() {
  const params = useSearchParams();
  const id = params.get("id") ?? "";
  const t = params.get("t");
  const tab = (params.get("tab") as Tab | null) ?? (t ? "transcricao" : "resumo");
  return <MeetingLoader key={`${id}|${t}|${tab}`} id={id} tab={tab} at={t ? Number(t) : null} />;
}

function MeetingLoader({ id, tab: initialTab, at }: { id: string; tab: Tab; at: number | null }) {
  const { tick, bump, live, track } = useApp();
  const { data: loaded, loading, reload, setData } = useLoad(() => (id ? api.getMeeting(id) : Promise.resolve(null)), `${id}|${tick}`);
  const processing = loaded?.status === "PROCESSING" || loaded?.status === "QUEUED";
  // Demo: consulta a cada 2 s. Real: o andamento chega pelo SSE (AppProvider.track); no fim, `tick` muda e recarrega.
  useEffect(() => {
    if (!processing) return;
    if (!IS_DEMO) return track(loaded.id, loaded.title, { id: loaded.id, queuePosition: loaded.queuePosition, etaText: loaded.etaText });
    const iv = setInterval(reload, 2000);
    return () => clearInterval(iv);
  }, [processing, reload, track, loaded?.id, loaded?.title, loaded?.queuePosition, loaded?.etaText]);
  const l = loaded ? live[loaded.id] : undefined;
  const data = loaded && processing && l && (l.status === "QUEUED" || l.status === "PROCESSING")
    ? { ...loaded, status: l.status, step: l.step, progress: l.progress, queuePosition: l.queuePosition ?? loaded.queuePosition, etaText: l.etaText ?? loaded.etaText }
    : loaded && processing && l?.status === "FAILED"
      ? { ...loaded, status: l.status, errorCode: l.errorCode ?? loaded.errorCode }
      : loaded;

  if (loading && data === undefined) {
    return (
      <div className="flex flex-col gap-4">
        <Skeleton className="h-10 w-2/3" />
        <Skeleton className="h-[320px]" />
      </div>
    );
  }
  if (!data) {
    return (
      <EmptyState title="Não encontramos esta reunião" text="Ela pode ter sido excluída ou o link está errado. Se alguém compartilhou com você, peça um link novo.">
        <Link href="/app/" className="inline-flex h-11 items-center rounded-full bg-azul px-6 font-bold text-white">Voltar para minhas reuniões</Link>
      </EmptyState>
    );
  }
  return <MeetingBody meeting={data} initialTab={initialTab} at={at} onChange={(fn) => setData((d) => (d ? fn(d) : d))} reload={() => { reload(); bump(); }} />;
}

function MeetingBody({ meeting: m, initialTab, at, onChange, reload }: { meeting: Meeting; initialTab: Tab; at: number | null; onChange: (fn: (m: Meeting) => Meeting) => void; reload: () => void }) {
  const router = useRouter();
  const { toast, bump, track, openUpload } = useApp();
  const [tab, setTab] = useState<Tab>(initialTab);
  const [shareOpen, setShareOpen] = useState(false);
  const [delOpen, setDelOpen] = useState(false);
  const [seekTo, setSeekTo] = useState<number | null>(at);
  const [pos, setPos] = useState(at ?? 0);
  const [editTitle, setEditTitle] = useState(false);
  const [title, setTitle] = useState(m.title);

  async function saveTitle() {
    setEditTitle(false);
    const v = title.trim();
    if (!v || v === m.title) return setTitle(m.title);
    onChange((x) => ({ ...x, title: v }));
    await api.patchMeeting(m.id, { title: v }).catch(() => toast({ text: "Não foi possível renomear.", tone: "err" }));
  }
  async function remove() {
    await api.deleteMeeting(m.id);
    bump();
    router.replace("/app/");
  }

  const done = m.status === "DONE";
  return (
    <div>
      <Link href="/app/" className="mb-4 inline-flex items-center gap-1.5 text-[14px] font-semibold text-ink-2 hover:text-azul">
        <ChevronIcon className="size-4 rotate-180" /> Minhas reuniões
      </Link>
      <div className="mb-6 flex flex-wrap items-start justify-between gap-4">
        <div className="min-w-0 flex-1 basis-[16rem]">
          {editTitle ? (
            <input autoFocus value={title} onChange={(e) => setTitle(e.target.value)} onBlur={() => void saveTitle()} onKeyDown={(e) => { if (e.key === "Enter") void saveTitle(); if (e.key === "Escape") { setTitle(m.title); setEditTitle(false); } }} aria-label="Título da reunião" className={cx(inputClass, "text-[24px] font-extrabold")} />
          ) : (
            <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
              <h1 className="font-display flex items-center gap-2 text-[26px] font-extrabold leading-tight tracking-[-0.03em] sm:text-[32px]">
                {m.title}
                <button type="button" onClick={() => setEditTitle(true)} aria-label="Renomear reunião" className="grid size-8 shrink-0 place-items-center rounded-full text-mute hover:bg-sand"><EditIcon className="size-4" /></button>
              </h1>
              {m.status !== "FAILED" && <StatusBadge status={m.status} />}
            </div>
          )}
          <p className="mt-1.5 text-[14px] text-mute">
            {done ? `${fullDate(m.createdAt)} · ${duration(m.durationSec)} · ${plural(m.speakers.length, "falante", "falantes")}` : m.status === "FAILED" ? `${fullDate(m.createdAt)} · ${duration(m.durationSec)}` : `Enviado ${sentAt(m.createdAt)} · ${duration(m.durationSec)} de áudio · idioma Português (Brasil)`}
          </p>
          {m.status === "FAILED" && <StatusBadge status="FAILED" className="mt-3" />}
        </div>
        {done && (
          <div className="flex gap-2">
            {FEATURES.share ? (
              <Button onClick={() => setShareOpen(true)}><ShareIcon className="size-[18px]" /> Compartilhar</Button>
            ) : (
              <Button variant="secondary" disabled title="Compartilhar por link chega em breve" aria-label="Compartilhar (em breve)"><ShareIcon className="size-[18px]" /> Compartilhar <SoonBadge /></Button>
            )}
            <Button variant="secondary" aria-label="Excluir reunião" onClick={() => setDelOpen(true)} className="!px-3.5"><TrashIcon className="size-[18px]" /></Button>
          </div>
        )}
      </div>

      {(m.status === "PROCESSING" || m.status === "QUEUED") && <Processing m={m} />}
      {m.status === "FAILED" && <Failed m={m} onRetry={async () => {
        try {
          const q = await api.reprocess(m.id);
          track(m.id, m.title, q);
          reload();
        } catch (e) {
          toast(e instanceof ApiError && e.status === 409
            ? { text: e.message, tone: "warn" }
            : { text: e instanceof ApiError ? e.message : "Não foi possível reprocessar. Tente de novo.", tone: "err" });
        }
      }} onUpload={openUpload} onDelete={() => setDelOpen(true)} />}

      {done && (
        <>
          <AudioTimeline m={m} pos={seekTo ?? pos} onSeek={(s) => { setPos(s); setSeekTo(s); setTab("transcricao"); }} />
          <div role="tablist" aria-label="Seções da reunião" className="mb-6 flex gap-1 border-b border-line">
            {TABS.map((t) => (
              <button key={t.id} role="tab" id={`tab-${t.id}`} aria-selected={tab === t.id} aria-controls={`painel-${t.id}`} onClick={() => setTab(t.id)} className={cx("-mb-px h-12 rounded-t-xl border-b-2 px-5 text-[15px] font-bold transition-colors", tab === t.id ? "border-azul text-azul" : "border-transparent text-ink-2 hover:text-ink")}>
                {t.label}
                {t.id === "tarefas" && <span className="ml-1.5 text-[12px] text-mute">{m.tasks.length}</span>}
              </button>
            ))}
          </div>
          <div role="tabpanel" id={`painel-${tab}`} aria-labelledby={`tab-${tab}`}>
            {tab === "resumo" && <SummaryTab m={m} onChange={onChange} goTranscript={() => setTab("transcricao")} goTasks={() => setTab("tarefas")} />}
            {tab === "transcricao" && <TranscriptTab m={m} seekTo={seekTo} onSeekDone={() => setSeekTo(null)} />}
            {tab === "tarefas" && <MeetingTasks m={m} onChange={onChange} seek={(s) => { setPos(s); setSeekTo(s); setTab("transcricao"); }} />}
          </div>
        </>
      )}

      <ShareModal open={shareOpen} onClose={() => setShareOpen(false)} meetingId={m.id} title={m.title} status={m.status} />
      <Modal open={delOpen} onClose={() => setDelOpen(false)} title="Excluir esta reunião?" width={460}>
        <p className="text-[15px] leading-[1.5] text-ink-2">Transcrição, resumo e tarefas serão apagados, e os links compartilhados deixam de funcionar. Não dá para desfazer.</p>
        <div className="mt-6 flex justify-end gap-3">
          <Button variant="ghost" onClick={() => setDelOpen(false)}>Cancelar</Button>
          <Button variant="danger" onClick={() => void remove()}>Excluir reunião</Button>
        </div>
      </Modal>
    </div>
  );
}

function queueText(m: Meeting) {
  const pos = m.queuePosition && m.queuePosition > 0 ? `Posição ${m.queuePosition} na fila.` : "Sua reunião é a próxima.";
  return m.etaText ? `${pos} Previsão: ${m.etaText}.` : pos;
}

function sentAt(iso: string) {
  const d = new Date(iso);
  const hm = `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  return new Date().toDateString() === d.toDateString() ? `hoje às ${hm}` : `em ${fullDate(iso)}`;
}

/** Andamento horizontal: 4 etapas (STEPS) ligadas por uma trilha. Etapa e progresso chegam pelo SSE (live) ou pela consulta do demo. */
function Stepper({ step, pct, queued }: { step: number; pct: number; queued: boolean }) {
  // Trilha: verde até a etapa atual; dali, azul proporcional ao progresso dentro da etapa (progresso total 0..1 dividido em 4).
  const at = queued ? 1 : step;
  const done = (at - 1) / (STEPS.length - 1);
  const within = queued ? 0 : Math.min(1, Math.max(0, pct * STEPS.length - (step - 1)));
  const partial = at < STEPS.length ? within / (STEPS.length - 1) : 0;
  return (
    <div className="relative">
      <div aria-hidden className="absolute left-[12.5%] right-[12.5%] top-[13px] h-[3px] rounded-full bg-line">
        <div className="absolute inset-y-0 left-0 rounded-full bg-ok transition-[width] duration-700 ease-out" style={{ width: `${done * 100}%` }} />
        <div className="absolute inset-y-0 rounded-full bg-azul transition-[width,left] duration-700 ease-out" style={{ left: `${done * 100}%`, width: `${partial * 100}%` }} />
      </div>
      <ol className="relative grid grid-cols-4">
        {STEPS.map((s, i) => {
          const state = i + 1 < at || (queued && i === 0) ? "ok" : i + 1 === at && !queued ? "now" : "todo";
          return (
            <li key={s} className="flex flex-col items-center gap-2 text-center" aria-current={state === "now" ? "step" : undefined}>
              <span className={cx("grid size-7 place-items-center rounded-full", state === "ok" && "bg-ok text-white", state === "now" && "bg-azul ring-4 ring-azul-line", state === "todo" && "border-2 border-line bg-white")}>
                {state === "ok" ? <CheckIcon className="size-4" /> : state === "now" ? <span className="size-2.5 rounded-full bg-white" /> : null}
              </span>
              <span className={cx("text-[12px] leading-tight sm:text-[13px]", state === "todo" ? "text-mute" : "font-bold text-ink")}>
                {s}
                <span className="sr-only">{state === "ok" ? " (concluída)" : state === "now" ? " (em andamento)" : " (a seguir)"}</span>
              </span>
            </li>
          );
        })}
      </ol>
    </div>
  );
}

function Processing({ m }: { m: Meeting }) {
  const queued = m.status === "QUEUED";
  const step = queued ? 0 : m.step ?? 1;
  const pct = m.progress ?? 0;
  const eta = Math.max(1, Math.round((1 - pct) * Math.max(1, m.durationSec / 600)));
  return (
    <div className="flex flex-col gap-6">
      <section className="rounded-[24px] border border-line bg-white p-5 shadow-soft sm:px-8 sm:py-7" aria-labelledby="andamento-t">
        <div className="mb-6 flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
          <h2 id="andamento-t" className="text-[18px] font-bold tracking-[-0.01em]">Andamento</h2>
          <p className="text-[13px] font-semibold text-azul-2 sm:text-[14px]" aria-live="polite">{queued ? queueText(m) : `Etapa ${step} de 4 · faltam cerca de ${eta} min`}</p>
        </div>
        <div role="progressbar" aria-label="Andamento do processamento" aria-valuemin={0} aria-valuemax={100} aria-valuenow={queued ? 0 : Math.round(pct * 100)} aria-valuetext={queued ? "Na fila" : `Etapa ${step} de 4: ${STEPS[Math.min(3, Math.max(0, step - 1))]}`}>
          <Stepper step={step} pct={pct} queued={queued} />
        </div>
      </section>
      <div className="grid gap-6 lg:grid-cols-[1.2fr_1fr]">
        <section className="flex flex-col items-center justify-center rounded-[24px] border border-line bg-white p-6 text-center shadow-soft sm:p-8" aria-live="polite">
          <div className="relative grid h-24 w-64 place-items-center" aria-hidden>
            <span className="absolute left-1/2 top-1/2 size-48 -translate-x-1/2 -translate-y-1/2 rounded-full bg-[radial-gradient(circle,rgba(143,177,247,0.45),transparent_68%)]" />
            {!queued && (
              <svg viewBox="0 0 256 96" className="logo-pulse absolute inset-0 size-full text-azul" fill="none" stroke="currentColor" strokeWidth="5" strokeLinecap="round">
                <path d="M62 30a40 40 0 0 0 0 36" />
                <path d="M46 20a56 56 0 0 0 0 56" opacity=".7" />
                <path d="M30 10a72 72 0 0 0 0 76" opacity=".45" />
                <path d="M194 30a40 40 0 0 1 0 36" />
                <path d="M210 20a56 56 0 0 1 0 56" opacity=".7" />
                <path d="M226 10a72 72 0 0 1 0 76" opacity=".45" />
              </svg>
            )}
            <Logo className={cx("relative size-[88px] text-ink", queued && "logo-pulse")} listenClassName="text-azul" />
          </div>
          <h2 className="font-display mt-4 text-[22px] font-extrabold tracking-[-0.035em]">{queued ? "Na fila para processar" : "Ouvindo sua reunião…"}</h2>
          <p className="mx-auto mt-1 max-w-[440px] text-[14px] leading-[1.5] text-ink-2">{queued ? queueText(m) : "Estamos transcrevendo o áudio em português."} Pode fechar a página: avisamos por e-mail quando estiver pronta.</p>
          {!queued && <ProgressBar value={pct} className="mt-6 w-full max-w-[240px]" />}
        </section>
        <section className="rounded-[24px] border border-line bg-white p-6 shadow-soft">
          <h2 className="text-[18px] font-bold tracking-[-0.01em]">O que você vai receber</h2>
          <ul className="mt-4 flex flex-col gap-3">
            {([["Resumo", MeetingsIcon, 3], ["Decisões", FlagIcon, 1], ["Tarefas", TasksIcon, 1]] as const).map(([t, Icon, lines]) => (
              <li key={t} className="rounded-2xl border border-line bg-bg p-4">
                <p className="flex items-center gap-2.5 text-[15px] font-bold">
                  <span className="grid size-8 place-items-center rounded-xl bg-azul-soft text-azul" aria-hidden><Icon className="size-4" /></span>
                  {t}
                </p>
                <div className="mt-3 flex flex-col gap-2 pl-[42px]" aria-hidden>
                  <span className="h-2 w-full animate-pulse rounded-full bg-line/70" />
                  {lines > 1 && <span className="h-2 w-full animate-pulse rounded-full bg-line/70" />}
                  {lines > 2 && <span className="h-2 w-2/5 animate-pulse rounded-full bg-line/70" />}
                </div>
              </li>
            ))}
          </ul>
          <p className="mt-4 flex items-center gap-2 text-[13px] text-ink-2"><LockIcon className="size-4 shrink-0 text-ink-2" /> Quando terminar, apagamos o áudio e mantemos só o texto no seu perfil.</p>
        </section>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------ Linha do tempo do áudio */
type Span = { start: number; end: number; color: number; name: string };

/** Pausas menores que isto entre duas falas ficam com a fala anterior, para a trilha não virar um pontilhado. */
const GAP_SEC = 8;

/** Falas na linha do tempo, nas posições reais (startSec..endSec) que a API devolve. */
function spansOf(m: Meeting): Span[] {
  const total = Math.max(1, m.durationSec);
  const segs = [...m.segments].sort((a, b) => a.startSec - b.startSec);
  return segs.map((s, i) => {
    const sp = m.speakers.find((x) => x.label === s.speaker);
    const start = Math.min(total, Math.max(0, s.startSec));
    const next = segs[i + 1]?.startSec;
    let end = Math.min(total, Math.max(s.endSec, start));
    if (next !== undefined && next > end && next - end < GAP_SEC) end = next;
    return { start, end, color: (sp?.color ?? 0) % 6, name: spName(sp, s.speaker) };
  });
}

function AudioTimeline({ m, pos, onSeek }: { m: Meeting; pos: number; onSeek: (s: number) => void }) {
  const total = Math.max(1, m.durationSec);
  const turns = spansOf(m);
  const track = useRef<HTMLDivElement>(null);
  const [hover, setHover] = useState<number | null>(null);
  /** Fala que contém o instante (ou nenhuma, numa pausa). */
  const at = (sec: number) => turns.find((t) => t.start <= sec && sec < Math.max(t.end, t.start + 1));
  /** Fala para onde um clique leva: a que contém o instante ou a próxima; no fim, a última. */
  const near = (sec: number) => at(sec) ?? turns.find((t) => t.start >= sec) ?? turns[turns.length - 1];
  const show = hover ?? pos;
  const cur = at(show);
  const secAt = (clientX: number) => {
    const r = track.current?.getBoundingClientRect();
    if (!r) return 0;
    return Math.round(Math.min(1, Math.max(0, (clientX - r.left) / r.width)) * total);
  };
  const go = (sec: number) => onSeek(near(sec)?.start ?? sec);
  function onKey(e: React.KeyboardEvent) {
    const i = turns.findIndex((t) => t === near(pos));
    if (e.key === "ArrowRight" || e.key === "ArrowLeft") {
      e.preventDefault();
      const step = e.key === "ArrowRight" ? (at(pos) ? 1 : 0) : -1;
      const t = turns[Math.min(turns.length - 1, Math.max(0, i + step))];
      if (t) onSeek(t.start);
    } else if (e.key === "Home" || e.key === "End") {
      e.preventDefault();
      const t = e.key === "Home" ? turns[0] : turns[turns.length - 1];
      if (t) onSeek(t.start);
    }
  }
  if (!turns.length) return null;
  return (
    <section aria-label="Linha do tempo do áudio" className="mb-6 flex flex-col gap-4 rounded-[20px] border border-line bg-white p-4 shadow-soft sm:flex-row sm:items-center sm:gap-6 sm:px-6 sm:py-5">
      <div className="flex items-center gap-4 sm:contents">
        <div className="w-[76px] shrink-0">
          <p className="text-[20px] font-extrabold tabular-nums tracking-[-0.02em]">{clock(show)}</p>
          <p className="truncate text-[12px] font-medium" style={{ color: cur ? SPEAKERS[cur.color] : undefined }}>{cur?.name ?? (show === 0 ? "início" : "pausa")}</p>
        </div>
        <div className="relative min-w-0 flex-1 py-3">
          <div
            ref={track}
            role="slider"
            tabIndex={0}
            aria-label="Ir para um trecho da transcrição"
            aria-valuemin={0}
            aria-valuemax={total}
            aria-valuenow={pos}
            aria-valuetext={`${clock(pos)}${at(pos) ? `, ${at(pos)?.name}` : ""}`}
            onKeyDown={onKey}
            onPointerMove={(e) => setHover(secAt(e.clientX))}
            onPointerLeave={() => setHover(null)}
            onClick={(e) => go(secAt(e.clientX))}
            className="relative h-3 cursor-pointer overflow-hidden rounded-full bg-neutral-soft"
          >
            {turns.map((t, i) => (
              <span key={i} aria-hidden className="absolute inset-y-0 min-w-[3px] border-r border-white opacity-85" style={{ left: `${(t.start / total) * 100}%`, width: `${((t.end - t.start) / total) * 100}%`, background: SPEAKERS[t.color] }} />
            ))}
          </div>
          <span aria-hidden className="pointer-events-none absolute top-1/2 size-[18px] -translate-x-1/2 -translate-y-1/2 rounded-full border-[3px] border-ink bg-white shadow-soft transition-[left] duration-300" style={{ left: `${(pos / total) * 100}%` }} />
          {hover !== null && <span aria-hidden className="pointer-events-none absolute top-1/2 h-6 w-0.5 -translate-x-1/2 -translate-y-1/2 rounded-full bg-ink/40" style={{ left: `${(hover / total) * 100}%` }} />}
        </div>
        <p className="shrink-0 text-[12px] font-bold tabular-nums text-ink-2">{clock(total)}</p>
      </div>
      <p className="inline-flex shrink-0 items-center gap-1.5 self-start rounded-full border border-line bg-neutral-soft px-3 py-1.5 text-[12px] font-semibold text-ink-2 sm:self-auto">
        <TrashIcon className="size-3.5" /> Áudio apagado após o processamento
      </p>
    </section>
  );
}

function Failed({ m, onRetry, onUpload, onDelete }: { m: Meeting; onRetry: () => Promise<void>; onUpload: () => void; onDelete: () => void }) {
  const [busy, setBusy] = useState(false);
  const f = failureOf(m.errorCode) ?? FAILURES.INTERNAL;
  const ActionIcon = f.action === "upload" ? UploadIcon : f.action === "wait" ? ClockIcon : AlertIcon;
  async function act() {
    if (f.action === "upload") return onUpload();
    setBusy(true);
    await onRetry();
    setBusy(false);
  }
  return (
    <div className="grid gap-4 lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)] lg:gap-6">
      <section className="flex flex-col justify-center rounded-[24px] border border-err-line bg-white p-6 shadow-soft sm:p-7" role="alert" aria-labelledby="falha-titulo">
        <span aria-hidden className="grid size-[52px] place-items-center rounded-2xl bg-err-soft text-err"><ActionIcon className="size-[26px]" /></span>
        <h2 id="falha-titulo" className="font-display mt-6 text-[22px] font-extrabold leading-[1.3] tracking-[-0.02em]">{f.title}</h2>
        <p className="mt-2 text-[15px] leading-[1.5] text-ink-2">{f.text}</p>
        <div className="mt-5 flex flex-wrap items-center gap-3">
          <Button variant={f.action === "wait" ? "secondary" : "primary"} disabled={busy} onClick={() => void act()}>
            {busy ? <Spinner /> : f.action === "upload" ? <UploadIcon className="size-[18px]" /> : null} {f.actionLabel}
          </Button>
          <Button variant="secondary" onClick={onDelete}>Excluir reunião</Button>
        </div>
        <p className="mt-4 text-[13px] text-mute">{f.hint}</p>
      </section>
      <section className="rounded-[24px] border border-line bg-white p-6 shadow-soft sm:p-7" aria-labelledby="falha-etapas">
        <h3 id="falha-etapas" className="text-[18px] font-bold tracking-[-0.01em]">O que aconteceu</h3>
        <ol className="mt-4 flex flex-col">
          {FAILURE_STEPS.map((t, i) => {
            const st = f.step === null ? (i === 0 ? "ok" : "wait") : i < f.step ? "ok" : i === f.step ? "err" : "wait";
            const d = st === "err" ? "Falhou aqui" : st === "ok" ? (i === 0 ? "Arquivo enviado" : "Concluída") : f.step === null ? "Interrompida" : "Não chegou a rodar";
            return (
              <li key={t} className="relative flex gap-3 pb-4 last:pb-0">
                {i < FAILURE_STEPS.length - 1 && <span aria-hidden className="absolute left-[13px] top-8 h-[calc(100%-36px)] w-0.5 rounded-full bg-line" />}
                <span aria-hidden className={cx("grid size-7 shrink-0 place-items-center rounded-full", st === "ok" && "bg-ok text-white", st === "err" && "bg-err text-white", st === "wait" && "border-2 border-track bg-white")}>
                  {st === "ok" ? <CheckIcon className="size-3.5" /> : st === "err" ? <CloseIcon className="size-3.5" /> : null}
                </span>
                <div>
                  <p className={cx("text-[15px] font-bold", st === "err" && "text-err", st === "wait" && "text-mute")}>{t}</p>
                  <p className="text-[13px] text-ink-2"><span className="sr-only">{st === "ok" ? "Concluída: " : st === "err" ? "Com falha: " : ""}</span>{d}</p>
                </div>
              </li>
            );
          })}
        </ol>
        <div className="mt-5 rounded-[14px] border border-line bg-bg px-4 py-2.5">
          <p className="text-[12px] font-semibold text-ink-2">Código do erro</p>
          <p className="break-all text-[13px] font-bold">{f.code}</p>
        </div>
        <a href="mailto:suporte@ouvira.app" className="mt-4 inline-flex rounded-full px-1 py-2 text-[14px] font-bold text-azul-2 hover:underline">Falar com o suporte</a>
      </section>
    </div>
  );
}

/* ------------------------------------------------------------ Resumo */
function Turn({ seg, m, term = "", active }: { seg: Segment; m: Meeting; term?: string; active?: boolean }) {
  const sp = m.speakers.find((s) => s.label === seg.speaker);
  const name = spName(sp, seg.speaker);
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (active) ref.current?.scrollIntoView({ block: "center", behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  }, [active]);
  let body: React.ReactNode = seg.text;
  if (term) {
    const i = seg.text.toLowerCase().indexOf(term.toLowerCase());
    if (i >= 0) body = (<>{seg.text.slice(0, i)}<mark className="rounded bg-azul-line px-0.5">{seg.text.slice(i, i + term.length)}</mark>{seg.text.slice(i + term.length)}</>);
  }
  return (
    <div ref={ref} className={cx("flex gap-3 rounded-2xl p-3 transition-colors duration-700", active && "bg-azul-soft")}>
      <Avatar letter={initials(name)} speaker={(sp?.color ?? 0) % 6} size={32} />
      <div className="min-w-0">
        <p className="text-[13px] font-bold" style={{ color: SPEAKERS[(sp?.color ?? 0) % 6] }}>
          {name} <span className="ml-1 font-medium text-mute">{clock(seg.startSec)}</span>
        </p>
        <p className="mt-0.5 text-[15px] leading-[1.6]">{body}</p>
      </div>
    </div>
  );
}

function parseSummary(s: string) {
  const lines = s.split("\n").map((l) => l.trim()).filter(Boolean);
  return { para: lines.filter((l) => !l.startsWith("- ")).join(" "), bullets: lines.filter((l) => l.startsWith("- ")).map((l) => l.slice(2)) };
}

function SummaryTab({ m, onChange, goTranscript, goTasks }: { m: Meeting; onChange: (fn: (m: Meeting) => Meeting) => void; goTranscript: () => void; goTasks: () => void }) {
  const { toast } = useApp();
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(m.summary);
  const [saving, setSaving] = useState(false);
  const { para, bullets } = parseSummary(m.summary);

  async function save() {
    setSaving(true);
    try {
      await api.patchMeeting(m.id, { summary: draft });
      onChange((x) => ({ ...x, summary: draft }));
      setEditing(false);
    } catch {
      toast({ text: "Não foi possível salvar o resumo.", tone: "err" });
    }
    setSaving(false);
  }

  async function renameSpeaker(label: string, name: string) {
    const speakers = m.speakers.map((s) => (s.label === label ? { ...s, name: name.trim() || s.label } : s));
    onChange((x) => ({ ...x, speakers }));
    await api.patchMeeting(m.id, { speakers }).catch(() => toast({ text: "Não foi possível renomear o falante.", tone: "err" }));
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_1.05fr]">
      <div className="order-2 flex flex-col gap-6 lg:order-1">
        <section className="rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6" aria-labelledby="falantes-t">
          <h2 id="falantes-t" className="text-[18px] font-extrabold tracking-[-0.02em]">Falantes</h2>
          <p className="mb-4 text-[13px] text-mute">Quem é este falante? Dê um nome e a transcrição inteira se atualiza.</p>
          <ul className="flex flex-col gap-3">
            {m.speakers.map((s) => (
              <li key={s.label} className="flex items-center gap-3">
                <Avatar letter={initials(spName(s, s.label))} speaker={s.color % 6} size={36} />
                <input defaultValue={/^SPEAKER_/.test(s.name) ? "" : s.name} placeholder="Digite o nome…" aria-label={`Nome do ${s.label}`} maxLength={60} onBlur={(e) => { if (e.target.value.trim() !== (/^SPEAKER_/.test(s.name) ? "" : s.name)) void renameSpeaker(s.label, e.target.value); }} onKeyDown={(e) => e.key === "Enter" && e.currentTarget.blur()} className={cx(inputClass, "h-11")} />
              </li>
            ))}
          </ul>
        </section>
        <section className="rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6" aria-labelledby="trecho-t">
          <div className="mb-2 flex items-center justify-between">
            <h2 id="trecho-t" className="text-[18px] font-extrabold tracking-[-0.02em]">Transcrição</h2>
            <button type="button" onClick={goTranscript} className="text-[14px] font-bold text-azul-2 hover:underline">Ver completa</button>
          </div>
          <div className="flex flex-col">
            {m.segments.slice(0, 4).map((s, i) => <Turn key={i} seg={s} m={m} />)}
          </div>
        </section>
      </div>

      <div className="order-1 flex flex-col gap-6 lg:order-2">
        <section className="rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6" aria-labelledby="resumo-t">
          <div className="mb-3 flex items-center justify-between">
            <h2 id="resumo-t" className="text-[18px] font-extrabold tracking-[-0.02em]">Resumo</h2>
            {!editing && <Button variant="ghost" size="sm" onClick={() => { setDraft(m.summary); setEditing(true); }}><EditIcon className="size-4" /> Editar</Button>}
          </div>
          {editing ? (
            <>
              <textarea value={draft} onChange={(e) => setDraft(e.target.value)} rows={9} aria-label="Editar resumo" className="w-full rounded-2xl border border-line p-4 text-[15px] leading-[1.6] focus:border-azul focus:outline-none focus:ring-4 focus:ring-azul-soft" />
              <p className="mt-2 text-[13px] text-mute">Comece uma linha com “- ” para virar tópico.</p>
              <div className="mt-4 flex justify-end gap-3">
                <Button variant="ghost" onClick={() => setEditing(false)}>Cancelar</Button>
                <Button onClick={() => void save()} disabled={saving || !draft.trim()}>{saving ? <Spinner /> : null} Salvar</Button>
              </div>
            </>
          ) : (
            <>
              <p className="text-[15px] leading-[1.65]">{para}</p>
              {bullets.length > 0 && (
                <ul className="mt-3 list-disc space-y-1.5 pl-5 text-[15px] leading-[1.55] marker:text-azul">
                  {bullets.map((b, i) => <li key={i}>{b}</li>)}
                </ul>
              )}
            </>
          )}
        </section>
        <section className="rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6" aria-labelledby="dec-t">
          <h2 id="dec-t" className="mb-3 text-[18px] font-extrabold tracking-[-0.02em]">Decisões</h2>
          {m.decisions.length ? (
            <ul className="flex flex-col gap-2.5">
              {m.decisions.map((d, i) => (
                <li key={i} className="flex gap-3 rounded-2xl bg-azul-soft/60 p-3.5 text-[15px] font-medium"><span aria-hidden className="mt-2 size-2 shrink-0 rounded-full bg-azul" />{d}</li>
              ))}
            </ul>
          ) : <p className="text-[14px] text-mute">Nenhuma decisão encontrada nesta conversa.</p>}
        </section>
        <section className="rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6" aria-labelledby="tar-t">
          <div className="mb-3 flex items-center justify-between">
            <h2 id="tar-t" className="text-[18px] font-extrabold tracking-[-0.02em]">Tarefas</h2>
            <button type="button" onClick={goTasks} className="text-[14px] font-bold text-azul-2 hover:underline">Ver e adicionar</button>
          </div>
          {m.tasks.length ? <TaskList tasks={m.tasks} m={m} onChange={onChange} /> : <p className="text-[14px] text-mute">Nenhuma tarefa por aqui.</p>}
        </section>
      </div>
    </div>
  );
}

function TaskList({ tasks, m, onChange, seek }: { tasks: Task[]; m: Meeting; onChange: (fn: (m: Meeting) => Meeting) => void; seek?: (s: number) => void }) {
  const { toast, bump, track, openUpload } = useApp();
  async function toggle(t: Task) {
    onChange((x) => ({ ...x, tasks: x.tasks.map((y) => (y.id === t.id ? { ...y, done: !t.done } : y)) }));
    try {
      await api.setTaskDone(t.id, !t.done);
      bump();
    } catch {
      onChange((x) => ({ ...x, tasks: x.tasks.map((y) => (y.id === t.id ? { ...y, done: t.done } : y)) }));
      toast({ text: "Não foi possível atualizar a tarefa.", tone: "err" });
    }
  }
  return (
    <ul className="flex flex-col gap-2">
      {tasks.map((t) => (
        <li key={t.id} className="flex items-start gap-3 rounded-2xl border border-line p-3.5">
          <input type="checkbox" checked={t.done} onChange={() => void toggle(t)} aria-label={`Concluir: ${t.text}`} className="mt-1 size-5 shrink-0 accent-azul" />
          <div className="min-w-0 flex-1">
            <p className={cx("text-[15px] font-semibold", t.done && "text-mute line-through")}>{t.text}</p>
            <p className="mt-0.5 text-[13px] text-mute">
              {t.owner ? `${/^SPEAKER_/.test(t.owner) ? m.speakers.find((s) => s.label === t.owner)?.name ?? t.owner : t.owner}` : "Sem responsável"}
              {t.due ? ` · ${t.due}` : ""}
            </p>
            {seek && <button type="button" onClick={() => seek(t.startSec)} className="mt-1 inline-flex items-center gap-1 text-[13px] font-bold text-azul-2 hover:underline"><ClockIcon className="size-3.5" /> Ver no trecho · {clock(t.startSec)}</button>}
          </div>
        </li>
      ))}
    </ul>
  );
}

function MeetingTasks({ m, onChange, seek }: { m: Meeting; onChange: (fn: (m: Meeting) => Meeting) => void; seek: (s: number) => void }) {
  const [text, setText] = useState("");
  const open = m.tasks.filter((t) => !t.done).length;
  async function add() {
    const v = text.trim();
    if (!v) return;
    setText("");
    const t = await api.addTask(m.id, v);
    if (t) onChange((x) => ({ ...x, tasks: [...x.tasks, t] }));
  }
  return (
    <div className="max-w-[760px]">
      <Notice tone="info" className="mb-5">A Ouvira sugeriu estas tarefas e os responsáveis a partir da conversa. Revise antes de compartilhar.</Notice>
      <h2 className="text-[20px] font-extrabold tracking-[-0.02em]">Tarefas da reunião</h2>
      <p className="mb-4 text-[14px] text-mute">{plural(open, "aberta", "abertas")} · {plural(m.tasks.length - open, "concluída", "concluídas")}</p>
      <TaskList tasks={m.tasks} m={m} onChange={onChange} seek={seek} />
      <form className="mt-4" onSubmit={(e) => { e.preventDefault(); void add(); }}>
        <input value={text} onChange={(e) => setText(e.target.value)} placeholder="Escreva uma nova tarefa e aperte Enter" aria-label="Nova tarefa" maxLength={200} className={inputClass} />
      </form>
    </div>
  );
}

/* ------------------------------------------------------------ Transcrição */
function TranscriptTab({ m, seekTo, onSeekDone }: { m: Meeting; seekTo: number | null; onSeekDone: () => void }) {
  const { toast } = useApp();
  const [q, setQ] = useState("");
  const [who, setWho] = useState("");
  const term = q.trim();
  const list = m.segments.filter((s) => (!who || s.speaker === who) && (!term || s.text.toLowerCase().includes(term.toLowerCase())));
  const target = seekTo === null ? -1 : m.segments.reduce((acc, s, i) => (s.startSec <= seekTo + 1 ? i : acc), 0);
  const targetSeg = target >= 0 ? m.segments[target] : null;

  useEffect(() => {
    if (seekTo === null) return;
    const t = setTimeout(onSeekDone, 4000);
    return () => clearTimeout(t);
  }, [seekTo, onSeekDone]);

  const asText = () => m.segments.map((s) => `[${clock(s.startSec)}] ${spName(m.speakers.find((x) => x.label === s.speaker), s.speaker)}: ${s.text}`).join("\n\n");
  async function copy() {
    try {
      await navigator.clipboard.writeText(asText());
      toast({ text: "Transcrição copiada", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível copiar.", tone: "err" });
    }
  }
  function download() {
    const url = URL.createObjectURL(new Blob([`${m.title}\n\n${asText()}\n`], { type: "text/plain;charset=utf-8" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = `${m.title.replace(/[^\p{L}\p{N}]+/gu, "-").toLowerCase()}.txt`;
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center gap-3">
        <input value={q} onChange={(e) => setQ(e.target.value)} type="search" placeholder="Buscar na transcrição" aria-label="Buscar na transcrição" className={cx(inputClass, "h-11 max-w-[320px] flex-1")} />
        <select value={who} onChange={(e) => setWho(e.target.value)} aria-label="Filtrar por falante" className={cx(inputClass, "h-11 w-auto min-w-[180px]")}>
          <option value="">Todos os falantes</option>
          {m.speakers.map((s) => <option key={s.label} value={s.label}>{spName(s, s.label)}</option>)}
        </select>
        <div className="ml-auto flex gap-2">
          <Button variant="secondary" size="sm" onClick={() => void copy()}><CopyIcon className="size-4" /> Copiar texto</Button>
          <Button variant="secondary" size="sm" onClick={download}><DownloadIcon className="size-4" /> Exportar .txt</Button>
        </div>
      </div>
      <p className="mb-3 text-[13px] text-mute" aria-live="polite">{plural(list.length, "trecho", "trechos")} em {plural(new Set(list.map((s) => s.speaker)).size, "falante", "falantes")}</p>
      {list.length === 0 ? (
        <p className="py-10 text-center text-[15px] text-mute"><AlertIcon className="mx-auto mb-2 size-6" />Nenhum trecho encontrado.</p>
      ) : (
        <div className="flex max-w-[860px] flex-col rounded-[24px] border border-line bg-white p-3 shadow-soft sm:p-4">
          {list.map((s, i) => <Turn key={`${s.startSec}-${i}`} seg={s} m={m} term={term} active={targetSeg === s} />)}
        </div>
      )}
    </div>
  );
}
