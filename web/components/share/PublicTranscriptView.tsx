"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { Avatar } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { AlertIcon, ClockIcon, LinkIcon } from "@/components/app/icons";
import { buttonClass } from "@/components/app/buttonClass";
import { Skeleton, Spinner } from "@/components/app/ui";
import { ErrorCard } from "@/components/share/PublicShareView";
import { ApiError, api } from "@/lib/api";
import { clock, duration, initials, plural } from "@/lib/format";
import { SPEAKERS } from "@/lib/tokens";
import type { PublicTranscript, Speaker } from "@/lib/types";

type State =
  | { kind: "loading" }
  | { kind: "ok"; data: PublicTranscript }
  | { kind: "missing"; rid?: string }
  | { kind: "limited"; rid?: string }
  | { kind: "offline"; rid?: string };

const spName = (s: Speaker | undefined, label: string) => (s && !/^SPEAKER_/.test(s.name) ? s.name : `Falante ${Number(label.slice(-2)) + 1 || ""}`.trim());
const color = (s: Speaker | undefined) => SPEAKERS[(s?.color ?? 0) % 6];
const card = "rounded-[24px] border border-line bg-white p-5 shadow-soft sm:p-6";
/** UTM para medir quantas pessoas chegam pela transcrição enviada aos participantes. */
const CTA = "/?utm_source=transcricao&utm_medium=email&utm_campaign=participantes#lista";
const longDate = (iso: string) => new Date(iso).toLocaleDateString("pt-BR", { day: "numeric", month: "long", year: "numeric" });

/** Página pública só com a transcrição, sem áudio nem resumo. A chamada leva à lista de espera enquanto o beta é fechado. */
export function PublicTranscriptView() {
  const [state, setState] = useState<State>({ kind: "loading" });
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    const token = decodeURIComponent(window.location.hash.replace(/^#/, "")).trim();
    if (!token) return setState({ kind: "missing" });
    setBusy(true);
    try {
      setState({ kind: "ok", data: await api.getPublicTranscript(token) });
    } catch (e) {
      const err = e instanceof ApiError ? e : null;
      const rid = err?.requestId;
      if (err?.code === "SHARE_RATE_LIMITED" || err?.status === 429) setState({ kind: "limited", rid });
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
    if (state.kind === "ok") document.title = `${state.data.title} · Transcrição · Ouvira`;
  }, [state]);

  return (
    <div className="min-h-dvh bg-bg text-ink">
      <header className="border-b border-line bg-white">
        <div className="mx-auto flex h-16 max-w-[1320px] items-center justify-between px-4 sm:px-8">
          <Link href="/" aria-label="Ouvira, página inicial"><Logo variant="completo" className="h-7 w-auto text-ink" /></Link>
          <Link href={CTA} className={buttonClass("primary", "sm")}>Quero testar</Link>
        </div>
      </header>
      {state.kind === "loading" && (
        <main className="mx-auto max-w-[800px] px-4 py-10 sm:py-14" aria-busy="true">
          <Skeleton className="h-10 w-3/4" />
          <Skeleton className="mt-3 h-5 w-1/2" />
          <Skeleton className="mt-8 h-72 w-full rounded-[24px]" />
          <p className="mt-6 flex items-center justify-center gap-2 text-[14px] text-mute"><Spinner /> Carregando a transcrição…</p>
        </main>
      )}
      {state.kind === "ok" && <Transcript d={state.data} />}
      {state.kind === "missing" && (
        <ErrorCard icon={<LinkIcon className="size-7" />} tone="info" title="Transcrição indisponível" rid={state.rid}
          text="Este link não existe ou a reunião foi apagada por quem gravou. Confira se copiou o endereço inteiro." />
      )}
      {state.kind === "limited" && (
        <ErrorCard icon={<AlertIcon className="size-7" />} tone="warn" title="Muitas tentativas" rid={state.rid}
          text="Este endereço foi aberto muitas vezes em pouco tempo. Espere um minuto e tente de novo." retry={() => void load()} busy={busy} />
      )}
      {state.kind === "offline" && (
        <ErrorCard icon={<AlertIcon className="size-7" />} tone="warn" title="Não foi possível abrir a transcrição" rid={state.rid}
          text="Confira sua internet e tente de novo em instantes." retry={() => void load()} busy={busy} />
      )}
    </div>
  );
}

function Transcript({ d }: { d: PublicTranscript }) {
  const sp = (label: string) => d.speakers.find((s) => s.label === label);
  return (
    <main className="mx-auto max-w-[800px] px-4 py-10 sm:py-14">
      <span className="inline-block rounded-full border border-azul-line bg-azul-soft px-4 py-1 text-[12px] font-bold uppercase tracking-[0.06em] text-azul-2">Transcrição da reunião</span>
      <h1 className="font-display mt-4 text-[30px] font-extrabold leading-[1.1] tracking-[-0.035em] sm:text-[40px]">{d.title}</h1>
      <p className="mt-3 flex items-start gap-1.5 text-[15px] text-ink-2 [&>svg]:mt-[3px]">
        <ClockIcon className="size-4 shrink-0" /><span>{longDate(d.createdAt)} · {duration(d.durationSec)} · {plural(d.speakers.length, "falante", "falantes")}</span>
      </p>
      <Cta />
      <section className={`${card} mt-6`} aria-labelledby="t-tr">
        <h2 id="t-tr" className="mb-2 text-[18px] font-extrabold tracking-[-0.02em]">Transcrição</h2>
        {d.segments.length ? (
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
        ) : <p className="text-[14px] text-mute">Esta reunião não tem falas transcritas.</p>}
      </section>
      <Cta bottom />
    </main>
  );
}

function Cta({ bottom }: { bottom?: boolean }) {
  return (
    <aside className={`${bottom ? "mt-8" : "mt-6"} flex flex-col gap-4 rounded-[24px] bg-ink p-5 text-white sm:flex-row sm:items-center sm:justify-between sm:p-6`}>
      <div className="flex items-start gap-3">
        <Logo className="mt-0.5 size-7 shrink-0" />
        <div>
          <p className="text-[16px] font-bold">{bottom ? "Quer isso nas suas reuniões?" : "Esta reunião foi transcrita pelo Ouvira"}</p>
          <p className="mt-1 text-[14px] leading-[1.5] text-white/75">O Ouvira entra nas suas chamadas do Meet, Teams e Zoom, separa quem falou e entrega resumo, decisões e tarefas em português.</p>
        </div>
      </div>
      <Link href={CTA} className={`${buttonClass("primary", "md")} shrink-0`}>Entrar na lista de espera</Link>
    </aside>
  );
}
