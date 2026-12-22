"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { ApiError, api } from "@/lib/api";
import { watchLive } from "@/lib/events";
import { clock } from "@/lib/format";
import type { LiveSegment, Meeting } from "@/lib/types";
import { useApp } from "./AppProvider";
import { ClockIcon, LockIcon } from "./icons";
import { Button, Card, Modal, Notice, Skeleton, buttonClass } from "./ui";

/** Notas da IA em markdown simples: títulos (#), listas (- ou *) e parágrafos. */
function Notes({ md }: { md: string }) {
  const blocks: { kind: "h" | "li" | "p"; text: string }[] = md
    .split("\n")
    .map((l) => l.trim())
    .filter(Boolean)
    .map((l) => {
      const text = l.replace(/\*\*(.+?)\*\*/g, "$1");
      if (/^#{1,6}\s/.test(text)) return { kind: "h" as const, text: text.replace(/^#+\s*/, "") };
      if (/^[-*]\s/.test(text)) return { kind: "li" as const, text: text.slice(2) };
      return { kind: "p" as const, text };
    });
  const out: React.ReactNode[] = [];
  let items: string[] = [];
  const flush = () => {
    if (items.length) out.push(<ul key={`u${out.length}`} className="ml-4 list-disc space-y-1">{items.map((t, i) => <li key={i}>{t}</li>)}</ul>);
    items = [];
  };
  for (const b of blocks) {
    if (b.kind === "li") {
      items.push(b.text);
      continue;
    }
    flush();
    out.push(b.kind === "h"
      ? <h3 key={`h${out.length}`} className="pt-1 text-[13px] font-semibold text-ink">{b.text}</h3>
      : <p key={`p${out.length}`}>{b.text}</p>);
  }
  flush();
  return <div className="flex flex-col gap-2 text-[13px] leading-[1.55] text-ink-2">{out}</div>;
}

const hm = (iso: string) => {
  const d = new Date(iso);
  return `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
};

/**
 * Reunião ao vivo: a transcrição chega trecho a trecho e as notas da IA se atualizam (SSE `live.segment` e
 * `live.notes`). Quando a reunião sai de LIVE (Parar, aba fechada, cota), `onEnded` recarrega a tela normal.
 */
export function LiveMeeting({ m, onEnded }: { m: Meeting; onEnded: () => void }) {
  const { toast, track } = useApp();
  const [segments, setSegments] = useState<LiveSegment[] | null>(null);
  const [notes, setNotes] = useState<{ md: string; at: string | null } | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [paused, setPaused] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const [stopping, setStopping] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const endRef = useRef(onEnded);
  const listRef = useRef<HTMLOListElement>(null);
  const follow = useRef(true);

  useEffect(() => {
    endRef.current = onEnded;
  });

  useEffect(() => {
    let alive = true;
    let stop: (() => void) | null = null;
    const add = (list: LiveSegment[]) =>
      setSegments((cur) => {
        const byId = new Map((cur ?? []).map((s) => [s.id, s]));
        for (const s of list) byId.set(s.id, s);
        return [...byId.values()].sort((a, b) => a.startMs - b.startMs);
      });
    api.getLive(m.id).then((v) => {
      if (!alive) return;
      add(v.segments);
      setPaused(Boolean(v.paused));
      if (v.notesMd) setNotes({ md: v.notesMd, at: v.notesUpdatedAt });
      stop = watchLive(m.id, {
        status: (e) => { if (e.status !== "LIVE") endRef.current(); },
        segment: (s) => add([s]),
        paused: setPaused,
        notes: (n) => setNotes({ md: n.notesMd, at: n.updatedAt }),
      });
    }).catch((e: unknown) => {
      if (!alive) return;
      // 409: a reunião já saiu de LIVE entre o carregamento e agora.
      if (e instanceof ApiError && e.status === 409) return endRef.current();
      setError(e instanceof ApiError ? e : new ApiError("Não deu certo. Tente de novo em instantes.", 0));
    });
    return () => {
      alive = false;
      stop?.();
    };
  }, [m.id, attempt]);

  // Rola até o fim conforme os trechos chegam, a menos que a pessoa tenha subido para reler.
  useEffect(() => {
    const el = listRef.current;
    if (el && follow.current) el.scrollTop = el.scrollHeight;
  }, [segments]);

  async function stopNow() {
    setStopping(true);
    try {
      const q = await api.stopLive(m.id);
      setConfirm(false);
      track(m.id, m.title, q);
      onEnded();
    } catch (e) {
      toast({ text: e instanceof ApiError ? e.message : "Não foi possível parar agora. Tente de novo.", tone: "err" });
      if (e instanceof ApiError && e.status === 409) onEnded();
    } finally {
      setStopping(false);
    }
  }

  if (error?.status === 402) {
    return (
      <Card className="flex flex-col items-center px-6 py-12 text-center">
        <LockIcon className="size-6 text-ink-2" />
        <h2 className="mt-3 text-[16px] font-semibold">Notas ao vivo são dos planos pagos</h2>
        <p className="mt-1.5 max-w-[440px] text-[13px] leading-[1.55] text-ink-2">No Pro, você acompanha a transcrição e as notas enquanto a reunião acontece. O resumo completo continua chegando no fim, em qualquer plano.</p>
        <Link href="/app/planos/" className={buttonClass("primary", "md", "mt-5")}>Ver planos</Link>
      </Card>
    );
  }
  if (error) {
    return (
      <Notice tone="error">
        {error.message}{" "}
        <button type="button" onClick={() => { setError(null); setAttempt((n) => n + 1); }} className="font-semibold underline">Tentar de novo</button>
      </Notice>
    );
  }

  const last = segments?.at(-1);
  return (
    <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_340px]">
      <Card aria-labelledby="ao-vivo-t" className="flex min-h-[420px] flex-col">
        <div className="flex items-center justify-between gap-3 border-b border-line px-5 py-3">
          <h2 id="ao-vivo-t" className="text-[14px] font-semibold">Transcrição ao vivo</h2>
          <p className="text-[12px] text-mute">{last ? `${clock(last.endMs / 1000)} transcritos` : "Aguardando o primeiro trecho"}</p>
        </div>
        <p className="flex items-center gap-2 border-b border-line bg-ceu-2 px-5 py-2 text-[12px] text-ink-2">
          <ClockIcon className="size-3.5 shrink-0" /> O texto chega em blocos, a cada 2 minutos, com até uns 2 minutos e meio de atraso. Os nomes dos falantes aparecem no resumo final.
        </p>
        {paused ? (
          <p role="status" className="border-b border-line px-5 py-3 text-[13px] leading-[1.55] text-ink">A transcrição ao vivo está em pausa. A reunião continua sendo gravada e o texto completo sai no fim.</p>
        ) : (
          <p className="flex items-center gap-2 px-5 pt-3 text-[12px] text-mute">
            <span aria-hidden className="size-2 shrink-0 animate-pulse rounded-full bg-azul" /> Ouvindo a reunião. O próximo bloco aparece em até 2 minutos.
          </p>
        )}
        {segments === null ? (
          <div className="flex flex-col gap-3 p-5"><Skeleton className="h-4 w-3/4" /><Skeleton className="h-4 w-2/3" /><Skeleton className="h-4 w-1/2" /></div>
        ) : segments.length === 0 ? (
          <p className="m-auto max-w-[360px] px-5 py-10 text-center text-[13px] leading-[1.55] text-mute">Ainda não chegou nenhum trecho. Assim que a extensão mandar os primeiros 2 minutos de áudio, o texto aparece aqui.</p>
        ) : (
          <ol ref={listRef} aria-live="polite" aria-label="Trechos da transcrição" onScroll={(e) => { const el = e.currentTarget; follow.current = el.scrollHeight - el.scrollTop - el.clientHeight < 48; }} className="flex max-h-[560px] flex-col gap-3 overflow-y-auto px-5 py-4">
            {segments.map((s) => (
              <li key={s.id} className="flex gap-3 text-[14px] leading-[1.55]">
                <span className="w-12 shrink-0 pt-0.5 text-[12px] tabular-nums text-mute">{clock(s.startMs / 1000)}</span>
                <p className="min-w-0 flex-1 text-ink">{s.text}</p>
              </li>
            ))}
          </ol>
        )}
      </Card>
      <div className="flex flex-col gap-4">
        <Card>
          <div className="flex items-center justify-between gap-3 border-b border-line px-5 py-3">
            <h2 className="text-[14px] font-semibold">Notas ao vivo</h2>
            {notes?.at && <span className="text-[12px] text-mute">Atualizadas às {hm(notes.at)}</span>}
          </div>
          <div className="px-5 py-4" aria-live="polite">
            {notes?.md ? <Notes md={notes.md} /> : <p className="text-[13px] leading-[1.55] text-mute">A IA escreve as notas a cada poucos minutos de conversa. A primeira versão aparece aqui.</p>}
          </div>
        </Card>
        <div className="rounded-lg border border-line bg-white p-5">
          <p className="text-[13px] font-semibold">Terminou a reunião?</p>
          <p className="mt-1.5 text-[13px] leading-[1.5] text-ink-2">Pare a gravação para gerar o resumo completo, com falantes, decisões e tarefas.</p>
          <Button variant="danger" className="mt-4 w-full" onClick={() => setConfirm(true)}>Parar gravação</Button>
        </div>
      </div>
      <Modal open={confirm} onClose={() => !stopping && setConfirm(false)} title="Parar a gravação ao vivo?" width={460}>
        <p className="text-[14px] leading-[1.5] text-ink-2">A extensão deixa de mandar áudio e a reunião entra na fila para o resumo completo. Não dá para retomar esta gravação depois.</p>
        <div className="mt-6 flex justify-end gap-2">
          <Button variant="secondary" disabled={stopping} onClick={() => setConfirm(false)}>Continuar gravando</Button>
          <Button variant="danger" disabled={stopping} onClick={() => void stopNow()}>{stopping ? "Parando…" : "Parar gravação"}</Button>
        </div>
      </Modal>
    </div>
  );
}
