"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { Avatar } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { LockIcon } from "@/components/ui/icons";
import { AlertIcon, ClockIcon, FlagIcon, LinkIcon, TasksIcon } from "@/components/app/icons";
import { buttonClass } from "@/components/app/buttonClass";
import { Skeleton, Spinner } from "@/components/app/ui";
import { ApiError, api } from "@/lib/api";
import { clock, duration, initials, plural } from "@/lib/format";
import { SPEAKERS } from "@/lib/tokens";
import type { PublicShare, Speaker } from "@/lib/types";

type State =
  | { kind: "loading" }
  | { kind: "ok"; data: PublicShare }
  | { kind: "expired" }
  | { kind: "missing"; rid?: string }
  | { kind: "limited"; rid?: string }
  | { kind: "offline"; rid?: string };

const spName = (s: Speaker | undefined, label: string) => (s && !/^SPEAKER_/.test(s.name) ? s.name : `Falante ${Number(label.slice(-2)) || ""}`.trim());
const color = (s: Speaker | undefined) => SPEAKERS[(s?.color ?? 0) % 6];
const card = "rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6";
const longDate = (iso: string) => new Date(iso).toLocaleDateString("pt-BR", { day: "numeric", month: "long", year: "numeric" });
const shortDate = (iso: string) => !/^\d{4}-\d{2}-\d{2}/.test(iso) ? iso : new Date(iso + (iso.length === 10 ? "T12:00:00" : "")).toLocaleDateString("pt-BR", { day: "numeric", month: "short" }).replace(".", "");

export function PublicShareView() {
  const [state, setState] = useState<State>({ kind: "loading" });
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    const token = decodeURIComponent(window.location.hash.replace(/^#/, "")).trim();
    if (!token) return setState({ kind: "missing" });
    setBusy(true);
    try {
      setState({ kind: "ok", data: await api.getPublicShare(token) });
    } catch (e) {
      const err = e instanceof ApiError ? e : null;
      const rid = err?.requestId;
      if (err?.code === "SHARE_EXPIRED" || err?.status === 410) setState({ kind: "expired" });
      else if (err?.code === "SHARE_RATE_LIMITED" || err?.status === 429) setState({ kind: "limited", rid });
      else if (err?.code === "SHARE_NOT_FOUND" || err?.status === 404 || err?.status === 400) setState({ kind: "missing", rid });
      else setState({ kind: "offline", rid });
    }
    setBusy(false);
  }, []);

  useEffect(() => {
    const first = setTimeout(() => void load(), 0);
    const onHash = () => {
      setState({ kind: "loading" });
      void load();
    };
    window.addEventListener("hashchange", onHash);
    return () => {
      clearTimeout(first);
      window.removeEventListener("hashchange", onHash);
    };
  }, [load]);

  useEffect(() => {
    if (state.kind === "ok") document.title = `${state.data.title} · Ouvira`;
  }, [state]);

  return (
    <div className="min-h-dvh bg-bg text-ink">
      <header className="border-b border-line bg-white">
        <div className="mx-auto flex h-16 max-w-[1320px] items-center justify-between px-4 sm:px-8">
          <Link href="/" aria-label="Ouvira, página inicial"><Logo variant="completo" className="h-7 w-auto text-ink" /></Link>
          <Link href="/" className="text-[14px] font-bold text-azul-2 hover:underline">Conheça o Ouvira</Link>
        </div>
      </header>
      {state.kind === "loading" && <Loading />}
      {state.kind === "ok" && <Summary d={state.data} />}
      {state.kind === "expired" && (
        <ErrorCard icon={<ClockIcon className="size-7" />} tone="warn" title="Este link expirou" text="Quem compartilhou definiu uma validade para ele. Peça um link novo para a pessoa que enviou." />
      )}
      {state.kind === "missing" && (
        <ErrorCard icon={<LinkIcon className="size-7" />} tone="info" title="Link indisponível" rid={state.rid}
          text="Este link não existe ou não está mais ativo. Confira se copiou o endereço inteiro ou peça um link novo para quem enviou." />
      )}
      {state.kind === "limited" && (
        <ErrorCard icon={<AlertIcon className="size-7" />} tone="warn" title="Muitas tentativas" rid={state.rid}
          text="Este endereço foi aberto muitas vezes em pouco tempo. Espere um minuto e tente de novo." retry={() => void load()} busy={busy} />
      )}
      {state.kind === "offline" && (
        <ErrorCard icon={<AlertIcon className="size-7" />} tone="warn" title="Não foi possível abrir o resumo" rid={state.rid}
          text="Confira sua internet e tente de novo em instantes." retry={() => void load()} busy={busy} />
      )}
    </div>
  );
}

function Loading() {
  return (
    <main className="mx-auto max-w-[800px] px-4 py-10 sm:py-14" aria-busy="true">
      <Skeleton className="h-7 w-48 rounded-full" />
      <Skeleton className="mt-5 h-10 w-3/4" />
      <Skeleton className="mt-3 h-5 w-1/2" />
      <Skeleton className="mt-8 h-48 w-full rounded-[24px]" />
      <Skeleton className="mt-5 h-32 w-full rounded-[24px]" />
      <p className="mt-6 flex items-center justify-center gap-2 text-[14px] text-mute"><Spinner /> Carregando o resumo…</p>
    </main>
  );
}

export function ErrorCard({ icon, tone, title, text, rid, retry, busy }: { icon: React.ReactNode; tone: "warn" | "info"; title: string; text: string; rid?: string; retry?: () => void; busy?: boolean }) {
  return (
    <main className="mx-auto flex max-w-[520px] flex-col items-center px-4 py-16 sm:py-24">
      <div className={`${card} w-full p-7 sm:p-8`}>
        <span className={`grid size-14 place-items-center rounded-2xl ${tone === "warn" ? "bg-amber-50 text-amber-700" : "bg-azul-soft text-azul-2"}`}>{icon}</span>
        <h1 className="font-display mt-5 text-[24px] font-extrabold tracking-[-0.03em] sm:text-[28px]">{title}</h1>
        <p className="mt-2 text-[15px] leading-[1.55] text-ink-2">{text}</p>
        {retry && (
          <button type="button" onClick={retry} disabled={busy} className={`${buttonClass("secondary", "md")} mt-5`}>{busy ? <Spinner /> : null} Tentar de novo</button>
        )}
        {rid && <p className="mt-4 text-[12px] text-mute">Código para o suporte: <span className="font-mono">{rid}</span></p>}
      </div>
      <p className="mt-10 text-center text-[14px] text-ink-2">Ouvira transcreve e resume reuniões em português.</p>
      <Link href="/" className="mt-1 text-[14px] font-bold text-azul-2 hover:underline">Conheça o Ouvira →</Link>
    </main>
  );
}

function Summary({ d }: { d: PublicShare }) {
  const lines = d.summary.split("\n").map((l) => l.trim()).filter(Boolean);
  const para = lines.filter((l) => !l.startsWith("- ")).join(" ");
  const bullets = lines.filter((l) => l.startsWith("- ")).map((l) => l.slice(2));
  const sp = (label: string) => d.speakers.find((s) => s.label === label);
  return (
    <main className="mx-auto max-w-[800px] px-4 py-10 sm:py-14">
      <span className="inline-block rounded-full border border-azul-line bg-azul-soft px-4 py-1 text-[12px] font-bold uppercase tracking-[0.06em] text-azul-2">Resumo compartilhado</span>
      <h1 className="font-display mt-4 text-[30px] font-extrabold leading-[1.1] tracking-[-0.035em] sm:text-[40px]">{d.title}</h1>
      <p className="mt-3 flex items-start gap-1.5 text-[15px] text-ink-2 [&>svg]:mt-[3px]">
        <ClockIcon className="size-4 shrink-0" /><span>{longDate(d.createdAt)} · {duration(d.durationSec)} · {plural(d.speakers.length, "falante", "falantes")}</span>
      </p>
      {d.speakers.length > 0 && (
        <ul className="mt-4 flex flex-wrap gap-2" aria-label="Falantes">
          {d.speakers.map((s) => (
            <li key={s.label} className="flex items-center gap-1.5 rounded-full bg-white px-3 py-1 text-[14px] font-semibold ring-1 ring-line" style={{ color: color(s) }}>
              <span aria-hidden className="size-2 rounded-full" style={{ background: color(s) }} />{spName(s, s.label)}
            </li>
          ))}
        </ul>
      )}
      <div className="mt-8 flex flex-col gap-5">
        <section className={card} aria-labelledby="p-res">
          <h2 id="p-res" className="mb-3 text-[18px] font-extrabold tracking-[-0.02em]">Resumo</h2>
          {para && <p className="text-[15px] leading-[1.65]">{para}</p>}
          {bullets.length > 0 && <ul className="mt-3 list-disc space-y-1.5 pl-5 text-[15px] leading-[1.55] marker:text-azul">{bullets.map((b, i) => <li key={i}>{b}</li>)}</ul>}
          {!para && !bullets.length && <p className="text-[14px] text-mute">Sem resumo.</p>}
        </section>
        <section className={card} aria-labelledby="p-dec">
          <h2 id="p-dec" className="mb-3 flex items-center gap-2 text-[18px] font-extrabold tracking-[-0.02em]"><FlagIcon className="size-5 text-azul" /> Decisões</h2>
          {d.decisions.length ? (
            <ul className="flex flex-col gap-2.5">
              {d.decisions.map((x, i) => <li key={i} className="flex gap-3 rounded-2xl bg-azul-soft/60 p-3.5 text-[15px] font-medium"><span aria-hidden className="mt-2 size-2 shrink-0 rounded-full bg-azul" />{x}</li>)}
            </ul>
          ) : <p className="text-[14px] text-mute">Nenhuma decisão encontrada nesta conversa.</p>}
        </section>
        <section className={card} aria-labelledby="p-tar">
          <h2 id="p-tar" className="mb-3 flex items-center gap-2 text-[18px] font-extrabold tracking-[-0.02em]"><TasksIcon className="size-5 text-azul" /> Tarefas</h2>
          {d.tasks.length ? (
            <ul className="flex flex-col gap-2">
              {d.tasks.map((t, i) => (
                <li key={i} className="flex items-center gap-3 rounded-2xl border border-line p-3">
                  <span aria-label={t.done ? "Feita" : "Pendente"} className={`grid size-5 shrink-0 place-items-center rounded-md border-2 ${t.done ? "border-azul bg-azul text-white" : "border-line"}`}>{t.done && <TasksIcon className="size-3.5" />}</span>
                  <span className={`min-w-0 flex-1 text-[15px] ${t.done ? "text-mute line-through" : ""}`}>{t.text}</span>
                  {t.due && <span className="flex shrink-0 items-center gap-1 rounded-full bg-bg px-2 py-0.5 text-[12px] font-semibold text-ink-2"><ClockIcon className="size-3.5" />{shortDate(t.due)}</span>}
                  {t.owner && <span title={t.owner}><Avatar letter={initials(t.owner)} speaker={(d.speakers.find((s) => spName(s, s.label) === t.owner)?.color ?? 0) % 6} size={28} /></span>}
                </li>
              ))}
            </ul>
          ) : <p className="text-[14px] text-mute">Nenhuma tarefa por aqui.</p>}
        </section>
        {d.includeTranscript && d.segments ? (
          <section className={card} aria-labelledby="p-tr">
            <h2 id="p-tr" className="mb-2 text-[18px] font-extrabold tracking-[-0.02em]">Transcrição</h2>
            <div className="flex flex-col">
              {d.segments.map((s, i) => {
                const who = sp(s.speaker);
                const name = spName(who, s.speaker);
                return (
                  <div key={i} className="flex gap-3 py-2.5">
                    <Avatar letter={initials(name)} speaker={(who?.color ?? 0) % 6} size={32} />
                    <div className="min-w-0">
                      <p className="text-[13px] font-bold" style={{ color: color(who) }}>{name} <span className="ml-1 font-medium text-mute">{clock(s.startSec)}</span></p>
                      <p className="mt-0.5 text-[15px] leading-[1.6]">{s.text}</p>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        ) : (
          <section className="flex gap-3 rounded-[20px] border-[1.5px] border-dashed border-line bg-white/60 p-5">
            <LockIcon className="mt-0.5 size-5 shrink-0 text-ink-2" />
            <div>
              <h2 className="text-[15px] font-bold">Transcrição não incluída</h2>
              <p className="mt-1 text-[14px] leading-[1.5] text-ink-2">Quem compartilhou incluiu só o resumo, as decisões e as tarefas. A transcrição não faz parte deste link.</p>
            </div>
          </section>
        )}
      </div>
      <p className="mt-8 text-[13px] text-mute">{d.expiresAt ? `Este link vale até ${longDate(d.expiresAt)}.` : "Este link não tem validade definida."}</p>
      <footer className="mt-6 flex flex-col gap-2 border-t border-line pt-6 sm:flex-row sm:items-center sm:justify-between">
        <p className="flex items-center gap-2.5 text-[14px] text-ink-2"><Logo className="size-6 shrink-0" /> Feito com Ouvira: transcrição e resumo de reuniões em português.</p>
        <Link href="/#lista" className="shrink-0 pl-8 text-[14px] font-bold text-azul-2 hover:underline sm:pl-0">Entrar na lista de espera →</Link>
      </footer>
    </main>
  );
}
