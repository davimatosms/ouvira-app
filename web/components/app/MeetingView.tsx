"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useMedia } from "./useMedia";
import { useEffect, useRef, useState } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { ApiError, IS_DEMO, api } from "@/lib/api";
import { prazoCsv } from "@/lib/csv";
import { copiarDecisoes, copiarTarefas, nomeArquivo, nomeCurto, renomearFalante, semNome, reuniaoTxt, transcricaoSrt, transcricaoVtt } from "@/lib/exportarReuniao";
import { FAILURES, FAILURE_STEPS, failureOf } from "@/lib/failures";
import { FEATURES } from "@/lib/features";
import { linkTrecho } from "@/lib/linkTrecho";
import { clock, duration, fullDate, initials, plural } from "@/lib/format";
import { SPEAKERS } from "@/lib/tokens";
import { motivoDaEspera } from "@/lib/usage";
import { useDocumentTitle } from "@/lib/useDocumentTitle";
import { useLoad } from "@/lib/useLoad";
import { usePerguntaFeedback } from "@/lib/usePerguntaFeedback";
import type { CoachReport, Meeting, Segment, Speaker, Task } from "@/lib/types";
import { useApp } from "./AppProvider";
import { AlertIcon, CheckIcon, ChevronIcon, ClockIcon, CloseIcon, CopyIcon, DownloadIcon, EditIcon, LinkIcon, PauseIcon, PlayIcon, SearchIcon, LockIcon, SendIcon, ShareIcon, TrashIcon, UploadIcon } from "./icons";
import { EnviarTranscricao } from "./EnviarTranscricao";
import { ExportModal } from "./ExportModal";
import { EngagementChip, EngagementDetail, MeetingMoodBar, MoodChip, levelOf, useInsights } from "./Insights";
import { LiveMeeting } from "./LiveMeeting";
import { ShareModal } from "./ShareModal";
import { Button, Card, EmptyState, Modal, Notice, ProgressBar, SectionLabel, Skeleton, SoonBadge, Spinner, StatusBadge, buttonClass, inputClass } from "./ui";
import { STEPS } from "@/lib/demo";

type Tab = "resumo" | "decisoes" | "tarefas" | "topicos" | "perguntas" | "tempo" | "coach";
const TAB_IDS: Tab[] = ["resumo", "decisoes", "tarefas", "topicos", "perguntas", "tempo", "coach"];

/** Atalho do celular: rola até a seção e leva o foco junto. */
function irAte(id: string) {
  const el = document.getElementById(id);
  el?.scrollIntoView({ block: "start" });
  el?.focus({ preventScroll: true });
}

const spName = (s: Speaker | undefined, label: string) => (s && !/^SPEAKER_/.test(s.name) ? s.name : `Falante ${Number(label.slice(-2)) || ""}`.trim());

export function MeetingView() {
  const params = useSearchParams();
  const id = params.get("id") ?? "";
  const t = params.get("t");
  const tabParam = params.get("tab") as Tab | null;
  const tab: Tab = tabParam && TAB_IDS.includes(tabParam) ? tabParam : "resumo";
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
  // Aba: "Reunião · Ouvira" enquanto carrega; depois o título da reunião (#272).
  useDocumentTitle(data?.title, "Reunião");

  if (loading && data === undefined) {
    return (
      <div className="flex flex-col gap-3">
        <Skeleton className="h-8 w-2/3" />
        <Skeleton className="h-[420px]" />
      </div>
    );
  }
  if (!data) {
    return (
      <EmptyState title="Não encontramos esta reunião" text="Ela pode ter sido excluída ou o link está errado. Se alguém compartilhou com você, peça um link novo.">
        <Link href="/app/" className={buttonClass("primary", "lg")}>Voltar para as reuniões</Link>
      </EmptyState>
    );
  }
  return <MeetingBody meeting={data} initialTab={initialTab} at={at} onChange={(fn) => setData((d) => (d ? fn(d) : d))} reload={() => { reload(); bump(); }} />;
}

function transcriptText(m: Meeting) {
  return m.segments.map((s) => `[${clock(s.startSec)}] ${spName(m.speakers.find((x) => x.label === s.speaker), s.speaker)}: ${s.text}`).join("\n\n");
}

function MeetingBody({ meeting: m, initialTab, at, onChange, reload }: { meeting: Meeting; initialTab: Tab; at: number | null; onChange: (fn: (m: Meeting) => Meeting) => void; reload: () => void }) {
  const router = useRouter();
  const { toast, bump, track, openUpload } = useApp();
  const [tab, setTab] = useState<Tab>(initialTab);
  const [shareOpen, setShareOpen] = useState(false);
  const [delOpen, setDelOpen] = useState(false);
  const [exportOpen, setExportOpen] = useState(false);
  const [seekTo, setSeekTo] = useState<number | null>(at);
  const [pos, setPos] = useState(at ?? 0);
  const [playing, setPlaying] = useState(false);
  const [editTitle, setEditTitle] = useState(false);
  const [title, setTitle] = useState(m.title);
  const audio = useRef<HTMLAudioElement>(null);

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
  /** Leva o transcrito (e o áudio, se existir) para o instante. */
  function seek(sec: number, play = false) {
    setPos(sec);
    setSeekTo(sec);
    const a = audio.current;
    if (a) {
      a.currentTime = sec;
      if (play) void a.play().catch(() => {});
    }
  }
  function setSpeed(r: number) {
    const a = audio.current;
    if (a) a.playbackRate = r;
  }
  function baixar(conteudo: string, extensao: string, tipo: string) {
    const url = URL.createObjectURL(new Blob([conteudo], { type: `${tipo};charset=utf-8` }));
    const a = document.createElement("a");
    a.href = url;
    a.download = nomeArquivo(m.title, extensao);
    a.click();
    URL.revokeObjectURL(url);
  }
  const download = () => baixar(reuniaoTxt(m), "txt", "text/plain");
  const done = m.status === "DONE";
  // Só a dona edita, ouve o áudio, envia para integrações, usa o coach e reprocessa (a API responde 404 aos demais).
  const owner = m.mine;
  const estreito = useMedia("(max-width: 1023px)");
  usePerguntaFeedback(done && owner, playing);
  const extraTabs: { id: Tab; label: string; n?: number }[] = [
    ...(m.topics?.length ? [{ id: "topicos" as const, label: "Tópicos", n: m.topics.length }] : []),
    ...(m.openQuestions?.length ? [{ id: "perguntas" as const, label: "Perguntas em aberto", n: m.openQuestions.length }] : []),
    ...(m.speakerStats.length ? [{ id: "tempo" as const, label: "Tempo de fala" }] : []),
    ...(owner && done ? [{ id: "coach" as const, label: "Coach de fala" }] : []),
  ];
  const tabs: { id: Tab; label: string; n?: number }[] = [{ id: "resumo", label: "Resumo" }, { id: "decisoes", label: "Decisões", n: m.decisions.length }, { id: "tarefas", label: "Tarefas", n: m.tasks.length }, ...extraTabs];
  const tabNow = tabs.some((t) => t.id === tab) ? tab : "resumo";

  return (
    <div>
      <nav aria-label="Trilha" className="mb-2 flex items-center gap-1.5 text-[13px] text-mute">
        <Link href="/app/" className="hover:text-azul">Reuniões</Link>
        <ChevronIcon className="size-3.5" />
        <span className="truncate text-ink-2">{m.title}</span>
      </nav>
      <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0 flex-1 basis-[16rem]">
          {editTitle ? (
            <input autoFocus value={title} onChange={(e) => setTitle(e.target.value)} onBlur={() => void saveTitle()} onKeyDown={(e) => { if (e.key === "Enter") void saveTitle(); if (e.key === "Escape") { setTitle(m.title); setEditTitle(false); } }} aria-label="Título da reunião" className={cx(inputClass, "h-10 text-[20px] font-extrabold")} />
          ) : (
            <h1 className="font-display flex items-center gap-1.5 text-[22px] font-extrabold leading-tight tracking-[-0.015em]">
              <span className="min-w-0 break-words">{m.title}</span>
              {owner && <button type="button" onClick={() => setEditTitle(true)} aria-label="Renomear reunião" className="grid size-7 shrink-0 place-items-center rounded-md text-mute hover:bg-sand"><EditIcon className="size-4" /></button>}
            </h1>
          )}
          <div className="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1.5 text-[13px] text-ink-2">
            <StatusBadge status={m.status} />
            <span>
              {done ? `${fullDate(m.createdAt)} · ${duration(m.durationSec)} · ${plural(m.speakers.length, "falante", "falantes")}` : m.status === "FAILED" ? `${fullDate(m.createdAt)} · ${duration(m.durationSec)}` : m.status === "LIVE" ? `Começou ${sentAt(m.createdAt)}` : `Enviado ${sentAt(m.createdAt)} · ${duration(m.durationSec)} de áudio`}
            </span>
          </div>
        </div>
        {done && (
          <div className="flex flex-wrap items-center gap-2">
            {owner && <Button variant="secondary" onClick={() => setExportOpen(true)}><SendIcon className="size-4" /> Enviar para…</Button>}
            {owner && <EnviarTranscricao meetingId={m.id} />}
            <Button variant="secondary" onClick={download}><DownloadIcon className="size-4" /> Baixar texto</Button>
            {m.segments.length > 0 && (
              <SubtitlesMenu
                onPick={(f) => (f === "srt" ? baixar(transcricaoSrt(m), "srt", "application/x-subrip") : baixar(transcricaoVtt(m), "vtt", "text/vtt"))}
              />
            )}
            {!owner ? null : FEATURES.share ? (
              <Button variant="secondary" onClick={() => setShareOpen(true)}><ShareIcon className="size-4" /> Compartilhar</Button>
            ) : (
              <Button variant="secondary" disabled title="Compartilhar por link chega em breve" aria-label="Compartilhar (em breve)"><ShareIcon className="size-4" /> Compartilhar <SoonBadge /></Button>
            )}
            {owner && <Button variant="secondary" aria-label="Excluir reunião" onClick={() => setDelOpen(true)} className="!px-2.5"><TrashIcon className="size-4" /></Button>}
          </div>
        )}
      </div>

      {m.status === "LIVE" && <LiveMeeting m={m} onEnded={reload} />}
      {(m.status === "PROCESSING" || m.status === "QUEUED") && <Processing m={m} />}
      {m.status === "FAILED" && <Failed m={m} owner={owner} onRetry={async () => {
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

      {done && estreito && (
        <nav aria-label="Atalhos da reunião" className="mb-3 flex flex-wrap gap-2">
          {owner && m.speakers.length > 0 && <Button variant="secondary" onClick={() => { setTab("resumo"); setTimeout(() => irAte("falantes"), 0); }}>Nomear falantes</Button>}
          <Button variant="secondary" onClick={() => irAte("transcricao")}>Ir para a transcrição</Button>
        </nav>
      )}

      {done && (
        <div className="grid grid-cols-[minmax(0,1fr)] gap-4 lg:grid-cols-[minmax(0,1.75fr)_minmax(0,1fr)]">
          {(() => {
          const transcricao = (
          <Card key="transcricao" id="transcricao" tabIndex={-1} className="flex min-h-0 scroll-mt-20 flex-col overflow-hidden lg:h-[calc(100dvh-200px)] lg:min-h-[480px]">
            <Player m={m} audio={audio} pos={seekTo ?? pos} playing={playing} setPlaying={setPlaying} setPos={setPos} onSeek={(s) => seek(s)} onRate={setSpeed} onChange={onChange} />
            <TranscriptPanel m={m} pos={pos} playing={playing} seekTo={seekTo} onSeekDone={() => setSeekTo(null)} onSeek={(s) => seek(s, true)} />
          </Card>
          );
          const secoes = (
          <Card key="secoes" className="flex min-h-0 flex-col overflow-hidden lg:h-[calc(100dvh-200px)] lg:min-h-[480px]">
            <div role="tablist" aria-label="Seções da reunião" className="flex shrink-0 gap-5 overflow-x-auto border-b border-line px-5">
              {tabs.map((t) => (
                <button key={t.id} role="tab" id={`tab-${t.id}`} aria-selected={tabNow === t.id} aria-controls={`painel-${t.id}`} onClick={() => setTab(t.id)} className={cx("-mb-px h-11 shrink-0 border-b-2 text-[13px] font-semibold transition-colors", tabNow === t.id ? "border-azul text-ink" : "border-transparent text-mute hover:text-ink")}>
                  {t.label}
                  {t.n !== undefined && <span className="ml-1.5 font-medium">{t.n}</span>}
                </button>
              ))}
            </div>
            <div role="tabpanel" id={`painel-${tabNow}`} aria-labelledby={`tab-${tabNow}`} className="min-h-0 flex-1 overflow-y-auto p-5">
              {tabNow === "resumo" && <SummaryTab m={m} onChange={onChange} />}
              {tabNow === "decisoes" && <DecisionsTab m={m} />}
              {tabNow === "tarefas" && <MeetingTasks m={m} onChange={onChange} seek={(s) => seek(s)} />}
              {tabNow === "topicos" && <TopicsTab m={m} seek={(s) => seek(s, true)} />}
              {tabNow === "perguntas" && <OpenQuestionsTab m={m} />}
              {tabNow === "tempo" && <SpeakingTimeTab m={m} />}
              {tabNow === "coach" && owner && <CoachTab meetingId={m.id} />}
            </div>
          </Card>
          );
          // No celular o resumo vem antes. A ordem muda no DOM, não só no CSS: foco e leitor de tela seguem a tela.
          return estreito ? [secoes, transcricao] : [transcricao, secoes];
          })()}
        </div>
      )}

      {owner && <ShareModal open={shareOpen} onClose={() => setShareOpen(false)} meetingId={m.id} title={m.title} status={m.status} />}
      {owner && <ExportModal open={exportOpen} onClose={() => setExportOpen(false)} meeting={m} />}
      <Modal open={delOpen} onClose={() => setDelOpen(false)} title="Excluir esta reunião?" width={460}>
        <p className="text-[14px] leading-[1.5] text-ink-2">Transcrição, resumo, tarefas e o áudio guardado serão apagados, e os links compartilhados deixam de funcionar. Não dá para desfazer.</p>
        <div className="mt-6 flex justify-end gap-2">
          <Button variant="secondary" onClick={() => setDelOpen(false)}>Cancelar</Button>
          <Button variant="danger" onClick={() => void remove()}>Excluir reunião</Button>
        </div>
      </Modal>
    </div>
  );
}

function sentAt(iso: string) {
  const d = new Date(iso);
  const hm = `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  return new Date().toDateString() === d.toDateString() ? `hoje às ${hm}` : `em ${fullDate(iso)}`;
}

function queueText(m: Meeting) {
  const pos = m.queuePosition && m.queuePosition > 0 ? `Posição ${m.queuePosition} na fila.` : "Sua reunião é a próxima.";
  return m.etaText ? `${pos} Previsão: ${m.etaText}.` : pos;
}

/* ------------------------------------------------------------ Processando: etapas verticais */
function Processing({ m }: { m: Meeting }) {
  const queued = m.status === "QUEUED";
  const step = queued ? 0 : m.step ?? 1;
  const pct = m.progress ?? 0;
  const eta = Math.max(1, Math.round((1 - pct) * Math.max(1, m.durationSec / 600)));
  const details: [string, string][] = [
    ["Duração", m.durationSec ? clock(m.durationSec) : "–"],
    ["Idioma", "Português (Brasil)"],
    ["Posição na fila", queued && m.queuePosition ? `${m.queuePosition}ª` : queued ? "Próxima" : "Processando"],
    ["Previsão", m.etaText ?? `cerca de ${eta} min`],
  ];
  return (
    <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_340px]">
      <Card aria-labelledby="andamento-t">
        <div className="flex items-center justify-between border-b border-line px-5 py-3">
          <h2 id="andamento-t" className="text-[14px] font-semibold">Andamento</h2>
          <p className="text-[12px] text-mute" aria-live="polite">{queued ? queueText(m) : `Etapa ${step} de ${STEPS.length}`}</p>
        </div>
        <ol className="px-5 py-3" aria-label="Etapas do processamento">
          {STEPS.map((s, i) => {
            const state = i + 1 < step || (queued && i === 0) ? "ok" : i + 1 === step && !queued ? "now" : "todo";
            const last = i === STEPS.length - 1;
            const within = Math.min(1, Math.max(0, pct * STEPS.length - (step - 1)));
            return (
              <li key={s} className="relative flex gap-4 pb-6 last:pb-2" aria-current={state === "now" ? "step" : undefined}>
                {!last && <span aria-hidden className={cx("absolute left-[11px] top-7 h-[calc(100%-28px)] w-px", state === "ok" ? "bg-azul" : "bg-line")} />}
                <span aria-hidden className={cx("relative grid size-[22px] shrink-0 place-items-center rounded-full", state === "ok" && "bg-ok text-white", state === "now" && "border-2 border-azul bg-white", state === "todo" && "border border-track bg-white")}>
                  {state === "ok" ? <CheckIcon className="size-3.5" /> : state === "now" ? <span className="size-2 rounded-full bg-azul" /> : null}
                </span>
                <div className="min-w-0 flex-1 pt-px">
                  <p className={cx("text-[14px]", state === "todo" ? "font-medium text-ink-2" : "font-semibold")}>
                    {s}
                    <span className="sr-only">{state === "ok" ? " (concluída)" : state === "now" ? " (em andamento)" : " (a seguir)"}</span>
                  </p>
                  <p className={cx("text-[12px]", state === "now" ? "text-azul" : "text-mute")}>{state === "ok" ? "Concluída" : state === "now" ? `Em andamento · ${Math.round(within * 100)}%` : "Aguardando"}</p>
                  {state === "now" && <ProgressBar value={within} label={`Progresso: ${s}`} className="mt-2 max-w-[360px]" />}
                </div>
              </li>
            );
          })}
        </ol>
      </Card>
      <div className="flex flex-col gap-4">
        {motivoDaEspera(m.etaText) && <Notice tone="info">{motivoDaEspera(m.etaText)}</Notice>}
        <Card>
          <h2 className="border-b border-line px-5 py-3 text-[14px] font-semibold">Detalhes</h2>
          <dl className="flex flex-col gap-2.5 px-5 py-4 text-[13px]">
            {details.map(([k, v]) => (
              <div key={k} className="flex justify-between gap-4"><dt className="text-mute">{k}</dt><dd className="text-right font-medium">{v}</dd></div>
            ))}
          </dl>
        </Card>
        <div className="rounded-lg border border-line bg-ceu-2 p-5">
          <p className="flex items-center gap-2 text-[13px] font-semibold"><ClockIcon className="size-4 text-azul" /> Você pode sair desta página</p>
          <p className="mt-2 text-[13px] leading-[1.5] text-ink-2">Avisamos por e-mail quando a reunião estiver pronta. O áudio fica guardado no seu perfil: 7 dias no Grátis e 1 ano nos planos pagos.</p>
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------ Player: faixa por falante */
type Span = { start: number; end: number; color: number; name: string };

/** Pausas menores que isto entre duas falas ficam com a fala anterior, para a trilha não virar um pontilhado. */
const GAP_SEC = 8;
const SPEEDS = [1, 1.25, 1.5, 2];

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

function Player({ m, audio, pos, playing, setPlaying, setPos, onSeek, onRate, onChange }: { m: Meeting; audio: React.RefObject<HTMLAudioElement | null>; pos: number; playing: boolean; setPlaying: (v: boolean) => void; setPos: (s: number) => void; onSeek: (s: number) => void; onRate: (r: number) => void; onChange: (fn: (m: Meeting) => Meeting) => void }) {
  const { toast } = useApp();
  const total = Math.max(1, m.durationSec);
  const turns = spansOf(m);
  const track = useRef<HTMLDivElement>(null);
  const [hover, setHover] = useState<number | null>(null);
  const [src, setSrc] = useState<string | null>(null);
  const [rate, setRate] = useState(1);
  const [delAudio, setDelAudio] = useState(false);
  // Áudio guardado: só a dona ouve (a API nega aos demais) e só nos planos pagos (402 no Grátis).
  const stored = m.mine && m.audioAvailable;
  const hasAudio = stored && m.playbackAllowed;
  const locked = stored && !m.playbackAllowed;
  const keptUntil = m.audioExpiresAt ? new Date(m.audioExpiresAt).toLocaleDateString("pt-BR", { day: "numeric", month: "short", year: "numeric" }).replace(/\./g, "") : null;

  // Ponto de extensão: toca GET /api/meetings/{id}/audio (com Authorization) via blob.
  useEffect(() => {
    if (!hasAudio) return;
    let url: string | null = null;
    let off = false;
    api.audioUrl(m.id, m.durationSec).then((u) => {
      if (off) URL.revokeObjectURL(u);
      else {
        url = u;
        setSrc(u);
      }
    }).catch(() => toast({ text: "Não foi possível carregar o áudio.", tone: "warn" }));
    return () => {
      off = true;
      if (url) URL.revokeObjectURL(url);
      setSrc(null);
    };
  }, [hasAudio, m.id, m.durationSec, toast]);

  /** Fala que contém o instante (ou nenhuma, numa pausa). */
  const at = (sec: number) => turns.find((t) => t.start <= sec && sec < Math.max(t.end, t.start + 1));
  /** Fala para onde um clique leva: a que contém o instante ou a próxima; no fim, a última. */
  const near = (sec: number) => at(sec) ?? turns.find((t) => t.start >= sec) ?? turns[turns.length - 1];
  const show = hover ?? pos;
  const cur = at(pos);
  const secAt = (clientX: number) => {
    const r = track.current?.getBoundingClientRect();
    if (!r) return 0;
    return Math.round(Math.min(1, Math.max(0, (clientX - r.left) / r.width)) * total);
  };
  // Com áudio, o clique leva ao segundo exato; sem áudio, à fala mais próxima.
  const go = (sec: number) => onSeek(src ? sec : near(sec)?.start ?? sec);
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
  function toggle() {
    const a = audio.current;
    if (!a) return;
    if (a.paused) void a.play().catch(() => {});
    else a.pause();
  }
  function cycleRate() {
    const next = SPEEDS[(SPEEDS.indexOf(rate) + 1) % SPEEDS.length];
    setRate(next);
    onRate(next);
  }
  async function removeAudio() {
    try {
      await api.deleteAudio(m.id);
      audio.current?.pause();
      setPlaying(false);
      onChange((x) => ({ ...x, audioAvailable: false, audioExpiresAt: undefined }));
      setDelAudio(false);
      toast({ text: "Áudio apagado. A transcrição continua aqui.", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível apagar o áudio.", tone: "err" });
    }
  }
  if (!turns.length) return null;
  return (
    <section aria-label="Player" className="flex shrink-0 flex-wrap items-center gap-x-4 gap-y-2 border-b border-line px-5 py-3.5">
      {hasAudio && src && <audio ref={audio} src={src} preload="metadata" onPlay={() => setPlaying(true)} onPause={() => setPlaying(false)} onEnded={() => setPlaying(false)} onTimeUpdate={(e) => setPos(Math.floor(e.currentTarget.currentTime))} />}
      {hasAudio && (
        <button type="button" onClick={toggle} disabled={!src} aria-label={playing ? "Pausar" : "Tocar"} className="grid size-7 shrink-0 place-items-center rounded-full bg-ink text-white hover:bg-navy-2 disabled:opacity-40">
          {playing ? <PauseIcon className="size-3.5" /> : <PlayIcon className="size-3.5 translate-x-px" />}
        </button>
      )}
      {locked && (
        <p className="flex min-w-0 shrink-0 flex-wrap items-center gap-x-2 gap-y-1 text-[12px] text-ink-2">
          <span className="inline-flex items-center gap-1.5 font-medium text-ink"><LockIcon className="size-3.5" /> Ouvir de novo é do plano Pro</span>
          <Link href="/app/planos/" className={buttonClass("primary", "sm")}>Fazer upgrade</Link>
        </p>
      )}
      <div className="w-[104px] shrink-0">
        <p className="text-[13px] font-medium tabular-nums">{clock(show)} <span className="font-normal text-mute">/ {clock(total)}</span></p>
        <p className="truncate text-[11px] font-medium" style={{ color: cur ? SPEAKERS[cur.color] : undefined }}>{cur?.name ?? (show === 0 ? "início" : "pausa")}</p>
      </div>
      <div className="relative min-w-[160px] flex-1 py-2.5">
        <div
          ref={track}
          role="slider"
          tabIndex={0}
          aria-label="Ir para um trecho da reunião"
          aria-valuemin={0}
          aria-valuemax={total}
          aria-valuenow={pos}
          aria-valuetext={`${clock(pos)}${cur ? `, ${cur.name}` : ""}`}
          onKeyDown={onKey}
          onPointerMove={(e) => setHover(secAt(e.clientX))}
          onPointerLeave={() => setHover(null)}
          onClick={(e) => go(secAt(e.clientX))}
          className="relative h-3.5 cursor-pointer overflow-hidden rounded-sm bg-neutral-soft"
        >
          {turns.map((t, i) => (
            <span key={i} aria-hidden className="absolute inset-y-0 min-w-[2px] border-r border-white opacity-30" style={{ left: `${(t.start / total) * 100}%`, width: `${((t.end - t.start) / total) * 100}%`, background: SPEAKERS[t.color] }} />
          ))}
        </div>
        <span aria-hidden className="pointer-events-none absolute top-1/2 h-[22px] w-0.5 -translate-x-1/2 -translate-y-1/2 rounded-full bg-azul" style={{ left: `${(pos / total) * 100}%` }} />
        {hover !== null && <span aria-hidden className="pointer-events-none absolute top-1/2 h-[22px] w-px -translate-x-1/2 -translate-y-1/2 bg-ink/40" style={{ left: `${(hover / total) * 100}%` }} />}
      </div>
      {stored && (
        <div className="flex shrink-0 items-center gap-1">
          {keptUntil && <span className={cx("text-[12px] text-mute", locked ? "" : "hidden xl:inline")}>Áudio guardado até {keptUntil}</span>}
          {hasAudio && <button type="button" onClick={cycleRate} aria-label={`Velocidade ${String(rate).replace(".", ",")}x`} className="h-7 rounded-md px-2 text-[12px] font-semibold text-ink-2 hover:bg-sand">{String(rate).replace(".", ",")}x</button>}
          <button type="button" onClick={() => setDelAudio(true)} className="inline-flex h-7 items-center gap-1.5 rounded-md px-2 text-[12px] font-medium text-ink-2 hover:bg-sand"><TrashIcon className="size-3.5" /> Apagar áudio</button>
        </div>
      )}
      <Modal open={delAudio} onClose={() => setDelAudio(false)} title="Apagar o áudio?" width={440}>
        <p className="text-[14px] leading-[1.5] text-ink-2">O áudio guardado será apagado do servidor. A transcrição, o resumo e as tarefas continuam no seu perfil.</p>
        <div className="mt-6 flex justify-end gap-2">
          <Button variant="secondary" onClick={() => setDelAudio(false)}>Cancelar</Button>
          <Button variant="danger" onClick={() => void removeAudio()}>Apagar áudio</Button>
        </div>
      </Modal>
    </section>
  );
}

/* ------------------------------------------------------------ Falhou */
function Failed({ m, owner, onRetry, onUpload, onDelete }: { m: Meeting; owner: boolean; onRetry: () => Promise<void>; onUpload: () => void; onDelete: () => void }) {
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
    <div className="grid gap-4 lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)]">
      <section className="flex flex-col justify-center rounded-lg border border-err-line bg-white p-6" role="alert" aria-labelledby="falha-titulo">
        <span aria-hidden className="grid size-10 place-items-center rounded-md bg-err-soft text-err"><ActionIcon className="size-5" /></span>
        <h2 id="falha-titulo" className="font-display mt-4 text-[20px] font-extrabold leading-[1.3] tracking-[-0.015em]">{f.title}</h2>
        <p className="mt-2 text-[14px] leading-[1.5] text-ink-2">{f.text}</p>
        {owner && <div className="mt-5 flex flex-wrap items-center gap-2">
          <Button variant={f.action === "wait" ? "secondary" : "primary"} size="lg" disabled={busy} onClick={() => void act()}>
            {busy ? <Spinner /> : f.action === "upload" ? <UploadIcon className="size-4" /> : null} {f.actionLabel}
          </Button>
          <Button variant="secondary" size="lg" onClick={onDelete}>Excluir reunião</Button>
        </div>}
        <p className="mt-4 text-[12px] text-mute">{f.hint}</p>
      </section>
      <Card className="p-6" aria-labelledby="falha-etapas">
        <h3 id="falha-etapas" className="text-[14px] font-semibold">O que aconteceu</h3>
        <ol className="mt-4 flex flex-col">
          {FAILURE_STEPS.map((t, i) => {
            const st = f.step === null ? (i === 0 ? "ok" : "wait") : i < f.step ? "ok" : i === f.step ? "err" : "wait";
            const d = st === "err" ? "Falhou aqui" : st === "ok" ? (i === 0 ? "Arquivo enviado" : "Concluída") : f.step === null ? "Interrompida" : "Não chegou a rodar";
            return (
              <li key={t} className="relative flex gap-3 pb-4 last:pb-0">
                {i < FAILURE_STEPS.length - 1 && <span aria-hidden className="absolute left-[10px] top-6 h-[calc(100%-28px)] w-px bg-line" />}
                <span aria-hidden className={cx("grid size-[22px] shrink-0 place-items-center rounded-full", st === "ok" && "bg-ok text-white", st === "err" && "bg-err text-white", st === "wait" && "border border-track bg-white")}>
                  {st === "ok" ? <CheckIcon className="size-3.5" /> : st === "err" ? <CloseIcon className="size-3.5" /> : null}
                </span>
                <div>
                  <p className={cx("text-[14px] font-semibold", st === "err" && "text-err", st === "wait" && "text-mute")}>{t}</p>
                  <p className="text-[12px] text-ink-2"><span className="sr-only">{st === "ok" ? "Concluída: " : st === "err" ? "Com falha: " : ""}</span>{d}</p>
                </div>
              </li>
            );
          })}
        </ol>
        <div className="mt-5 rounded-md border border-line bg-bg px-3.5 py-2.5">
          <p className="text-[12px] font-medium text-ink-2">Código do erro</p>
          <p className="break-all text-[13px] font-semibold">{f.code}</p>
        </div>
        <a href="mailto:ajuda@ouvira.app" className="mt-4 inline-flex text-[13px] font-semibold text-azul-2 hover:underline">Falar com o suporte</a>
      </Card>
    </div>
  );
}

/* ------------------------------------------------------------ Transcrição */
function Turn({ seg, m, term = "", active, onSeek }: { seg: Segment; m: Meeting; term?: string; active?: boolean; onSeek: (s: number) => void }) {
  const sp = m.speakers.find((s) => s.label === seg.speaker);
  const name = spName(sp, seg.speaker);
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (active) ref.current?.scrollIntoView({ block: "center", behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  }, [active]);
  let body: React.ReactNode = seg.text;
  if (term) {
    const i = seg.text.toLowerCase().indexOf(term.toLowerCase());
    if (i >= 0) body = (<>{seg.text.slice(0, i)}<mark className="rounded-sm bg-azul-line px-0.5">{seg.text.slice(i, i + term.length)}</mark>{seg.text.slice(i + term.length)}</>);
  }
  return (
    <div ref={ref} className={cx("group relative flex gap-3 rounded-md px-3 py-2.5 transition-colors duration-500", active && "bg-azul-soft")}>
      {active && <span aria-hidden className="absolute inset-y-0 left-0 w-[3px] rounded-full bg-azul" />}
      <Avatar letter={initials(name)} speaker={(sp?.color ?? 0) % 6} size={22} className="mt-px" />
      <div className="min-w-0">
        <p className="text-[13px] font-semibold" style={{ color: SPEAKERS[(sp?.color ?? 0) % 6] }}>
          {name}
          <button type="button" onClick={() => onSeek(seg.startSec)} aria-label={`Ir para ${clock(seg.startSec)}`} className="ml-2.5 text-[12px] font-normal tabular-nums text-mute hover:text-azul hover:underline">{clock(seg.startSec)}</button>
          <CopyTurnLink meetingId={m.id} startSec={seg.startSec} />
        </p>
        <p className="mt-0.5 text-[14px] leading-[21px]">{body}</p>
      </div>
    </div>
  );
}

/** Copia o link da fala (#273). Aparece no hover da fala e no foco do teclado; confirma no próprio botão. */
function CopyTurnLink({ meetingId, startSec }: { meetingId: string; startSec: number }) {
  const [copied, setCopied] = useState(false);
  useEffect(() => {
    if (!copied) return;
    const t = setTimeout(() => setCopied(false), 2000);
    return () => clearTimeout(t);
  }, [copied]);
  async function copy() {
    try {
      await navigator.clipboard.writeText(linkTrecho(window.location.origin, meetingId, startSec));
      setCopied(true);
    } catch {
      /* sem permissão de área de transferência: o botão só não confirma */
    }
  }
  return (
    <button
      type="button"
      onClick={() => void copy()}
      aria-label={copied ? "Link copiado" : `Copiar link deste trecho (${clock(startSec)})`}
      className={cx(
        "ml-2 inline-flex items-center gap-1 rounded px-1 align-middle text-[12px] font-normal text-mute transition-opacity hover:text-azul focus-visible:opacity-100",
        copied ? "opacity-100" : "opacity-0 group-hover:opacity-100 group-focus-within:opacity-100",
      )}
    >
      {copied ? <CheckIcon className="size-3.5 text-ok" /> : <LinkIcon className="size-3.5" />}
      <span aria-live="polite">{copied ? "Link copiado" : <span className="sr-only md:not-sr-only">Copiar link</span>}</span>
    </button>
  );
}

function TranscriptPanel({ m, pos, playing, seekTo, onSeekDone, onSeek }: { m: Meeting; pos: number; playing: boolean; seekTo: number | null; onSeekDone: () => void; onSeek: (s: number) => void }) {
  const { toast } = useApp();
  const [q, setQ] = useState("");
  const [who, setWho] = useState("");
  const term = q.trim();
  const list = m.segments.filter((s) => (!who || s.speaker === who) && (!term || s.text.toLowerCase().includes(term.toLowerCase())));
  const focusAt = seekTo ?? (playing ? pos : null);
  const target = focusAt === null ? -1 : m.segments.reduce((acc, s, i) => (s.startSec <= focusAt + 1 ? i : acc), 0);
  const targetSeg = target >= 0 ? m.segments[target] : null;

  useEffect(() => {
    if (seekTo === null) return;
    const t = setTimeout(onSeekDone, 4000);
    return () => clearTimeout(t);
  }, [seekTo, onSeekDone]);

  async function copy() {
    try {
      await navigator.clipboard.writeText(transcriptText(m));
      toast({ text: "Transcrição copiada", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível copiar.", tone: "err" });
    }
  }

  return (
    <>
      <div className="flex shrink-0 flex-wrap items-center gap-2 border-b border-line px-5 py-3">
        <div className="relative w-full max-w-[260px] min-w-[170px] flex-1">
          <SearchIcon className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-mute" />
          <input value={q} onChange={(e) => setQ(e.target.value)} type="search" placeholder="Buscar na transcrição" aria-label="Buscar na transcrição" className="h-[30px] w-full rounded-md border border-line bg-bg pl-8 pr-2 text-[13px] placeholder:text-mute focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft" />
        </div>
        <div role="group" aria-label="Filtrar por falante" className="flex flex-wrap gap-1.5">
          {m.speakers.map((s) => (
            <button key={s.label} type="button" aria-pressed={who === s.label} onClick={() => setWho(who === s.label ? "" : s.label)} className={cx("inline-flex h-[30px] items-center gap-1.5 rounded-md border px-2.5 text-[12px] font-medium", who === s.label ? "border-azul-line bg-azul-soft text-ink" : "border-line bg-white text-ink-2 hover:bg-sand")}>
              <span aria-hidden className="size-2 rounded-full" style={{ background: SPEAKERS[s.color % 6] }} />
              {nomeCurto(spName(s, s.label))}
            </button>
          ))}
        </div>
        <button type="button" onClick={() => void copy()} className="ml-auto inline-flex h-[30px] items-center gap-1.5 rounded-md px-2 text-[12px] font-medium text-ink-2 hover:bg-sand"><CopyIcon className="size-3.5" /> Copiar</button>
      </div>
      <div className="min-h-[260px] flex-1 overflow-y-auto px-2 py-2">
        {list.length === 0 ? (
          <p className="py-10 text-center text-[14px] text-mute"><AlertIcon className="mx-auto mb-2 size-5" />Nenhum trecho encontrado.</p>
        ) : (
          list.map((s, i) => <Turn key={`${s.startSec}-${i}`} seg={s} m={m} term={term} active={targetSeg === s} onSeek={onSeek} />)
        )}
      </div>
    </>
  );
}

/* ------------------------------------------------------------ Abas da direita */
/** Começo do aviso que a API grava quando a IA falha ao resumir (MeetingPipeline.SUMMARY_FAILED_PREFIX). */
const SUMMARY_FAILED_PREFIX = "O resumo desta reunião não ficou pronto";

function parseSummary(s: string) {
  const lines = s.split("\n").map((l) => l.trim()).filter(Boolean);
  return { para: lines.filter((l) => !l.startsWith("- ")).join(" "), bullets: lines.filter((l) => l.startsWith("- ")).map((l) => l.slice(2)) };
}

function SummaryTab({ m, onChange }: { m: Meeting; onChange: (fn: (m: Meeting) => Meeting) => void }) {
  const { toast } = useApp();
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(m.summary);
  const [saving, setSaving] = useState(false);
  const { para, bullets } = parseSummary(m.summary);
  const summaryFailed = m.summary.startsWith(SUMMARY_FAILED_PREFIX);
  const [retrying, setRetrying] = useState(false);

  async function retrySummary() {
    setRetrying(true);
    try {
      let s = await api.retrySummary(m.id);
      while (s.running) {
        await new Promise((r) => setTimeout(r, 8000));
        s = await api.summaryRetryStatus(m.id);
      }
      if (s.failed) {
        toast({ text: "A IA falhou de novo ao resumir. Tente daqui a alguns minutos.", tone: "err" });
      } else {
        const fresh = await api.getMeeting(m.id);
        if (fresh) onChange(() => fresh);
        toast({ text: "Resumo pronto.", tone: "ok" });
      }
    } catch (e) {
      toast({ text: e instanceof ApiError ? e.message : "Não foi possível refazer o resumo. Tente de novo.", tone: "err" });
    }
    setRetrying(false);
  }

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
    const { envio, lista } = renomearFalante(m.speakers, label, name);
    onChange((x) => ({ ...x, speakers: lista }));
    const updated = await api.patchMeeting(m.id, { speakers: envio }).catch(() => {
      toast({ text: "Não foi possível renomear o falante.", tone: "err" });
      return null;
    });
    // Mesmo nome em dois falantes junta os dois no servidor (#444): traz a lista e as falas já juntas.
    if (!updated) return;
    onChange((x) => ({ ...x, speakers: updated.speakers, segments: updated.segments, speakerStats: updated.speakerStats, tasks: updated.tasks }));
    if (updated.speakers.length < lista.length) toast({ text: "Falantes com o mesmo nome viraram um só.", tone: "ok" });
  }

  return (
    <div className="flex flex-col gap-5">
      <section aria-labelledby="resumo-t">
        <div className="mb-2 flex items-center justify-between">
          <SectionLabel><span id="resumo-t">Resumo</span></SectionLabel>
          {!editing && (
            <div className="flex items-center gap-1">
              {m.summary.trim() && <CopyButton text={m.summary} label="Copiar resumo" done="Resumo copiado" />}
              {m.mine && <button type="button" onClick={() => { setDraft(m.summary); setEditing(true); }} className="inline-flex h-6 items-center gap-1 rounded-md px-1.5 text-[12px] font-medium text-ink-2 hover:bg-sand"><EditIcon className="size-3.5" /> Editar</button>}
            </div>
          )}
        </div>
        {editing ? (
          <>
            <textarea value={draft} onChange={(e) => setDraft(e.target.value)} rows={9} aria-label="Editar resumo" className="w-full rounded-md border border-track p-3 text-[13px] leading-[1.6] focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft" />
            <p className="mt-1.5 text-[12px] text-mute">Comece uma linha com “- ” para virar tópico.</p>
            <div className="mt-3 flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setEditing(false)}>Cancelar</Button>
              <Button onClick={() => void save()} disabled={saving || !draft.trim()}>{saving ? <Spinner /> : null} Salvar</Button>
            </div>
          </>
        ) : (
          <>
            {para && <p className="text-[13px] leading-[19px]">{para}</p>}
            {bullets.length > 0 && (
              <ul className="mt-2 space-y-2 text-[13px] leading-[19px]">
                {bullets.map((b, i) => (
                  <li key={i} className="flex gap-2.5"><span aria-hidden className="mt-[7px] size-1 shrink-0 rounded-full bg-mute" />{b}</li>
                ))}
              </ul>
            )}
            {summaryFailed && m.mine && (
              <div className="mt-3">
                <Button onClick={() => void retrySummary()} disabled={retrying}>{retrying ? <Spinner /> : null} {retrying ? "Refazendo o resumo…" : "Refazer resumo"}</Button>
                <p className="mt-1.5 text-[12px] text-mute">Usa a transcrição salva, sem transcrever de novo. Pode levar alguns minutos.</p>
              </div>
            )}
          </>
        )}
      </section>
      <section id="falantes" tabIndex={-1} aria-labelledby="falantes-t" className="scroll-mt-20 border-t border-line pt-4">
        <SectionLabel className="mb-1"><span id="falantes-t">Falantes</span></SectionLabel>
        {m.mine && <p className="mb-3 text-[12px] text-mute">{(m.participants?.length ?? 0) > 0 ? "Toque em quem estava na chamada ou digite o nome. A transcrição inteira se atualiza." : "Dê um nome e a transcrição inteira se atualiza."} Se a mesma pessoa aparecer duas vezes, dê o mesmo nome às duas e elas viram uma só.</p>}
        <ul className="flex flex-col gap-2">
          {m.speakers.map((s) => (
            <li key={s.label} className="flex flex-col gap-1.5">
              {m.mine && semNome(s.name) && (m.participants?.length ?? 0) > 0 && (
                <NameChips names={m.participants ?? []} speakers={m.speakers} self={s.label} onPick={(n) => void renameSpeaker(s.label, n)} />
              )}
              <div className="flex items-center gap-2.5">
              <Avatar letter={initials(spName(s, s.label))} speaker={s.color % 6} size={24} />
              <input key={s.name} defaultValue={semNome(s.name) ? "" : s.name} placeholder={m.mine ? "Digite o nome…" : ""} readOnly={!m.mine} aria-label={`Nome do ${s.label}`} maxLength={60} onBlur={(e) => { if (e.target.value.trim() !== (semNome(s.name) ? "" : s.name)) void renameSpeaker(s.label, e.target.value); }} onKeyDown={(e) => e.key === "Enter" && e.currentTarget.blur()} className={cx(inputClass, "h-8 text-[13px]")} />
              </div>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}

/** Nomes da chamada como sugestão para um falante sem nome (#454). Um toque renomeia; nome já usado fica apagado. */
function NameChips({ names, speakers, self, onPick }: { names: string[]; speakers: Speaker[]; self: string; onPick: (name: string) => void }) {
  return (
    <div className="flex flex-wrap gap-1.5 pl-[34px]" role="group" aria-label={`Quem estava na chamada, para o ${spName(speakers.find((x) => x.label === self), self)}`}>
      {names.map((n) => {
        const dono = speakers.find((x) => x.label !== self && x.name.trim().toLowerCase() === n.trim().toLowerCase());
        return dono ? (
          <span key={n} className="inline-flex h-7 items-center rounded-full border border-line px-2.5 text-[12px] text-mute">
            {n} · já é o {spName(dono, dono.label)}
          </span>
        ) : (
          <button key={n} type="button" onClick={() => onPick(n)} className="inline-flex h-7 items-center rounded-full border border-track bg-white px-2.5 text-[12px] font-medium text-ink-2 hover:border-azul hover:text-azul focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-azul">
            {n}
          </button>
        );
      })}
    </div>
  );
}

/** "Copiar" no cabeçalho de Resumo, Decisões e Tarefas (#242). Também para quem só lê. */
function CopyButton({ text, label, done }: { text: string; label: string; done: string }) {
  const { toast } = useApp();
  async function copy() {
    try {
      await navigator.clipboard.writeText(text);
      toast({ text: done, tone: "ok" });
    } catch {
      toast({ text: "Não foi possível copiar.", tone: "err" });
    }
  }
  return (
    <button type="button" onClick={() => void copy()} aria-label={label} title={label} className="inline-flex h-6 items-center gap-1 rounded-md px-1.5 text-[12px] font-medium text-ink-2 hover:bg-sand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-azul">
      <CopyIcon className="size-3.5" /> Copiar
    </button>
  );
}

function DecisionsTab({ m }: { m: Meeting }) {
  if (!m.decisions.length) return <p className="text-[13px] text-mute">Nenhuma decisão encontrada nesta conversa.</p>;
  return (
    <section aria-labelledby="dec-t">
      <div className="mb-3 flex items-center justify-between">
        <SectionLabel><span id="dec-t">Decisões · {m.decisions.length}</span></SectionLabel>
        <CopyButton text={copiarDecisoes(m.decisions)} label="Copiar decisões" done="Decisões copiadas" />
      </div>
      <ul className="flex flex-col gap-2.5">
        {m.decisions.map((d, i) => (
          <li key={i} className="flex gap-2.5 text-[13px] font-medium leading-[19px]"><CheckIcon className="mt-0.5 size-3.5 shrink-0 text-ok" />{d}</li>
        ))}
      </ul>
    </section>
  );
}

function TaskList({ tasks, m, onChange, seek }: { tasks: Task[]; m: Meeting; onChange: (fn: (m: Meeting) => Meeting) => void; seek?: (s: number) => void }) {
  const { toast, bump } = useApp();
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
    <ul className="flex flex-col">
      {tasks.map((t) => {
        const owner = t.owner ? (/^SPEAKER_/.test(t.owner) ? m.speakers.find((s) => s.label === t.owner)?.name ?? t.owner : t.owner) : null;
        const sp = owner ? m.speakers.find((s) => s.name === owner || s.label === t.owner) : undefined;
        return (
          <li key={t.id} className="flex items-start gap-3 border-b border-line py-3 first:pt-0 last:border-b-0">
            <input type="checkbox" checked={t.done} onChange={() => void toggle(t)} disabled={!m.mine} aria-label={`Concluir: ${t.text}`} className="mt-0.5 size-3.5 shrink-0 accent-azul" />
            <div className="min-w-0 flex-1">
              <p className={cx("text-[13px] leading-[19px]", t.done && "text-mute line-through")}>{t.text}</p>
              <p className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-[12px] text-mute">
                {owner ? <><Avatar letter={initials(owner)} speaker={(sp?.color ?? 0) % 6} size={16} className="!text-[9px]" /> {owner}</> : "Sem responsável"}
                {t.due && <span>· {prazoCsv(t.due)}</span>}
                {seek && <button type="button" onClick={() => seek(t.startSec)} className="inline-flex items-center gap-1 font-medium text-azul-2 hover:underline"><ClockIcon className="size-3" /> {clock(t.startSec)}</button>}
              </p>
            </div>
          </li>
        );
      })}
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
    <section aria-labelledby="tar-t">
      <div className="mb-1 flex items-center justify-between">
        <SectionLabel><span id="tar-t">Tarefas · {plural(open, "aberta", "abertas")}</span></SectionLabel>
        {m.tasks.length > 0 && <CopyButton text={copiarTarefas(m.tasks, m.speakers)} label="Copiar tarefas" done="Tarefas copiadas" />}
      </div>
      <p className="mb-3 text-[12px] text-mute">Sugeridas pela Ouvira a partir da conversa. Revise antes de compartilhar.</p>
      {m.tasks.length ? <TaskList tasks={m.tasks} m={m} onChange={onChange} seek={seek} /> : <p className="text-[13px] text-mute">Nenhuma tarefa por aqui.</p>}
      {m.mine && <form className="mt-3" onSubmit={(e) => { e.preventDefault(); void add(); }}>
        <input value={text} onChange={(e) => setText(e.target.value)} placeholder="Nova tarefa (Enter para adicionar)" aria-label="Nova tarefa" maxLength={200} className={cx(inputClass, "h-8 text-[13px]")} />
      </form>}
    </section>
  );
}

/* ------------------------------------------------------------ Abas extras (tópicos, perguntas, tempo de fala, coach) */
function TopicsTab({ m, seek }: { m: Meeting; seek: (s: number) => void }) {
  return (
    <section aria-labelledby="top-t">
      <SectionLabel className="mb-3"><span id="top-t">Tópicos · {m.topics.length}</span></SectionLabel>
      <ul className="flex flex-col">
        {m.topics.map((t, i) => (
          <li key={i} className="flex items-baseline justify-between gap-3 border-b border-line py-2.5 text-[13px] last:border-b-0">
            <span className="font-medium">{t.title}</span>
            <button type="button" onClick={() => seek(t.startSec)} className="shrink-0 text-[12px] font-medium tabular-nums text-azul-2 hover:underline">{clock(t.startSec)}{t.endSec > t.startSec ? ` – ${clock(t.endSec)}` : ""}</button>
          </li>
        ))}
      </ul>
    </section>
  );
}

function OpenQuestionsTab({ m }: { m: Meeting }) {
  return (
    <section aria-labelledby="perg-t">
      <SectionLabel className="mb-3"><span id="perg-t">Perguntas em aberto · {m.openQuestions.length}</span></SectionLabel>
      <ul className="flex flex-col gap-3">
        {m.openQuestions.map((q, i) => (
          <li key={i} className="flex gap-2.5 text-[13px] leading-[19px]"><span aria-hidden className="mt-[7px] size-1 shrink-0 rounded-full bg-mute" />{q}</li>
        ))}
      </ul>
    </section>
  );
}

function SpeakingTimeTab({ m }: { m: Meeting }) {
  const insights = useInsights(m.id);
  return (
    <section aria-labelledby="fala-t">
      <SectionLabel className="mb-3"><span id="fala-t">Tempo de fala por pessoa</span></SectionLabel>
      {insights && <div className="mb-4"><MeetingMoodBar data={insights} /></div>}
      <ul className="flex flex-col gap-3.5">
        {m.speakerStats.map((s) => {
          const sp = m.speakers.find((x) => x.label === s.label);
          const pct = Math.round(s.percent);
          const color = SPEAKERS[(sp?.color ?? 0) % 6];
          const ins = insights?.speakers.find((x) => x.label === s.label);
          return (
            <li key={s.label}>
              <div className="mb-1 flex items-center justify-between text-[13px]">
                <span className="inline-flex items-center gap-2 font-medium"><span aria-hidden className="size-2 rounded-full" style={{ background: color }} />{spName(sp, s.label)}</span>
                <span className="tabular-nums text-mute">{clock(s.seconds)} · {pct}% · {plural(s.turns, "fala", "falas")}</span>
              </div>
              {ins && (ins.sentiment || ins.engagement) && (
                <div className="mb-1.5 flex flex-wrap items-center gap-1.5">
                  {ins.sentiment && <MoodChip mood={ins.sentiment} />}
                  {ins.engagement && <EngagementChip score={ins.engagement.score} level={levelOf(ins.engagement.score)} />}
                </div>
              )}
              <div role="progressbar" aria-label={`${spName(sp, s.label)}: ${pct}%`} aria-valuenow={pct} aria-valuemin={0} aria-valuemax={100} className="h-1 overflow-hidden rounded-full bg-neutral-soft">
                <div className="h-full rounded-full" style={{ width: `${pct}%`, background: color }} />
              </div>
            </li>
          );
        })}
      </ul>
    </section>
  );
}

const num = (n: number, d = 1) => n.toLocaleString("pt-BR", { minimumFractionDigits: d, maximumFractionDigits: d });

/** Coach: carregado só ao abrir a aba (GET /api/meetings/{id}/coach), só para a dona e com a reunião pronta. */
function CoachTab({ meetingId }: { meetingId: string }) {
  const { data, loading, error, reload } = useLoad<CoachReport>(() => api.getCoach(meetingId), `coach|${meetingId}`);
  const insights = useInsights(meetingId);
  if (loading && !data) return <div className="flex flex-col gap-3"><Skeleton className="h-6 w-1/2" /><Skeleton className="h-40" /></div>;
  if (error || !data) return <Notice tone="error">Não foi possível carregar o coach agora. <button type="button" onClick={reload} className="font-semibold underline">Tentar de novo</button></Notice>;
  return (
    <section aria-labelledby="coach-t" className="flex flex-col gap-4">
      <SectionLabel><span id="coach-t">Coach de fala</span></SectionLabel>
      <p className="-mt-2 text-[12px] text-mute">Calculado só da transcrição, sem IA: ritmo, vícios de linguagem, monólogos e interrupções de cada pessoa. Clima e engajamento são estimativas da fala.</p>
      {insights && <MeetingMoodBar data={insights} />}
      {data.speakers.map((c) => {
        const ins = insights?.speakers.find((x) => x.label === c.label);
        return (
        <div key={c.label} className="rounded-md border border-line p-3.5">
          <p className="text-[13px] font-semibold">{/^SPEAKER_/.test(c.name) ? `Falante ${Number(c.label.slice(-2)) || ""}`.trim() : c.name} <span className="font-normal text-mute">· {clock(c.talkSeconds)} de fala ({Math.round(c.talkPercent)}%)</span></p>
          <dl className="mt-2.5 grid grid-cols-2 gap-2">
            {([
              ["Ritmo", `${num(c.wordsPerMinute, 0)} palavras/min`],
              ["Vícios de linguagem", `${c.fillerTotal} (${num(c.fillersPerMinute)}/min)`],
              ["Maior monólogo", clock(c.longestMonologueSec)],
              ["Interrupções", `${c.interruptionsMade} feitas · ${c.interruptionsReceived} recebidas`],
            ] as const).map(([k, v]) => (
              <div key={k} className="rounded-md bg-bg px-3 py-2"><dt className="text-[12px] text-mute">{k}</dt><dd className="text-[13px] font-semibold">{v}</dd></div>
            ))}
          </dl>
          {c.fillers.length > 0 && <p className="mt-2.5 text-[12px] text-ink-2">Mais usados: {c.fillers.map((f) => `“${f.term}” ${f.count}x`).join(", ")}.</p>}
          {ins && (ins.sentiment || ins.engagement) && (
            <div className="mt-2.5 border-t border-line pt-2.5">
              <div className="flex flex-wrap items-center gap-1.5">
                {ins.sentiment && <MoodChip mood={ins.sentiment} prefix="Clima" />}
                {ins.engagement && <EngagementChip score={ins.engagement.score} level={levelOf(ins.engagement.score)} />}
              </div>
              {ins.sentiment?.reason && <p className="mt-1.5 text-[12px] leading-[1.5] text-ink-2">{ins.sentiment.reason}</p>}
              {ins.engagement && <EngagementDetail e={ins.engagement} />}
            </div>
          )}
        </div>
        );
      })}
    </section>
  );
}

const LEGENDAS = [
  { id: "srt", label: "Legendas .srt" },
  { id: "vtt", label: "Legendas .vtt" },
] as const;

/** Menu "Baixar legendas": abre com clique, Enter, Espaço ou seta; setas, Home e End andam; Esc fecha e volta ao botão. */
function SubtitlesMenu({ onPick }: { onPick: (formato: "srt" | "vtt") => void }) {
  const [open, setOpen] = useState(false);
  const wrap = useRef<HTMLDivElement>(null);
  const btn = useRef<HTMLButtonElement>(null);
  const items = useRef<(HTMLButtonElement | null)[]>([]);
  const focusItem = (i: number) => items.current[(i + LEGENDAS.length) % LEGENDAS.length]?.focus();

  useEffect(() => {
    if (!open) return;
    const fora = (e: PointerEvent) => { if (!wrap.current?.contains(e.target as Node)) setOpen(false); };
    document.addEventListener("pointerdown", fora);
    return () => document.removeEventListener("pointerdown", fora);
  }, [open]);

  function abrir(i = 0) {
    setOpen(true);
    requestAnimationFrame(() => focusItem(i));
  }
  function fechar() {
    setOpen(false);
    btn.current?.focus();
  }
  function onMenuKey(e: React.KeyboardEvent) {
    const atual = items.current.findIndex((el) => el === document.activeElement);
    if (e.key === "ArrowDown") { e.preventDefault(); focusItem(atual + 1); }
    else if (e.key === "ArrowUp") { e.preventDefault(); focusItem(atual - 1); }
    else if (e.key === "Home") { e.preventDefault(); focusItem(0); }
    else if (e.key === "End") { e.preventDefault(); focusItem(LEGENDAS.length - 1); }
    else if (e.key === "Escape") { e.preventDefault(); fechar(); }
    else if (e.key === "Tab") setOpen(false);
  }

  return (
    <div ref={wrap} className="relative">
      <button
        ref={btn}
        type="button"
        className={buttonClass("secondary")}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls="menu-legendas"
        onClick={() => (open ? setOpen(false) : abrir())}
        onKeyDown={(e) => {
          if (e.key === "ArrowDown") { e.preventDefault(); abrir(0); }
          else if (e.key === "ArrowUp") { e.preventDefault(); abrir(LEGENDAS.length - 1); }
        }}
      >
        <DownloadIcon className="size-4" /> Baixar legendas <ChevronIcon className={cx("size-3.5 transition-transform", open ? "-rotate-90" : "rotate-90")} />
      </button>
      {open && (
        <div id="menu-legendas" role="menu" aria-label="Baixar legendas" onKeyDown={onMenuKey} className="absolute right-0 z-20 mt-1.5 min-w-[11rem] rounded-xl border border-line bg-white p-1 shadow-lg">
          {LEGENDAS.map((f, i) => (
            <button
              key={f.id}
              ref={(el) => { items.current[i] = el; }}
              type="button"
              role="menuitem"
              tabIndex={-1}
              onClick={() => { onPick(f.id); fechar(); }}
              className="flex w-full items-center rounded-lg px-3 py-2 text-left text-[14px] text-ink hover:bg-sand focus-visible:bg-sand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-azul"
            >
              {f.label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
