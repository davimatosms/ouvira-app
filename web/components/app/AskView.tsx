"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { Avatar } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { api } from "@/lib/api";
import { FEATURES } from "@/lib/features";
import { clock, initials, when } from "@/lib/format";
import type { Answer, AskHistoryItem } from "@/lib/types";
import { useApp } from "./AppProvider";
import { PlusIcon, SendIcon, SparkIcon, TrashIcon } from "./icons";
import { Button, EmptyState, Notice, PageHeader, SectionLabel, SoonBadge, buttonClass } from "./ui";

const SUGGESTIONS = ["O que ficou decidido sobre o prazo do Projeto X?", "Quais tarefas estão com o Carlos?", "Resuma a última reunião com o cliente", "Quem falou sobre orçamento?"];
type Msg = { q: string; a?: Answer; error?: string };

export function AskView() {
  return FEATURES.ask ? <AskChat /> : <AskSoon />;
}

function AskSoon() {
  return (
    <div>
      <PageHeader title="Perguntar" sub="Respostas só com base nas suas reuniões, sempre com a fonte." action={<SoonBadge className="!px-2 !py-1 !text-[12px]" />} />
      <EmptyState title="Perguntar chega em breve" text="Logo você vai poder perguntar sobre qualquer reunião e receber a resposta com o trecho de origem. Enquanto isso, o resumo, as decisões e as tarefas de cada reunião já estão prontos.">
        <Link href="/app/" className={buttonClass("primary", "lg")}>Ver as reuniões</Link>
      </EmptyState>
    </div>
  );
}

function AskChat() {
  const { me } = useApp();
  const name = me?.name ?? me?.email ?? "";
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [q, setQ] = useState("");
  const [busy, setBusy] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  /** Perguntas recentes. null = a rota falhou ou ainda não carregou: a tela segue sem a lista. */
  const [recent, setRecent] = useState<AskHistoryItem[] | null>(null);

  async function loadRecent() {
    try {
      setRecent(await api.askHistory(20));
    } catch {
      setRecent(null);
    }
  }

  useEffect(() => {
    void loadRecent();
  }, []);

  async function removeRecent(id: string) {
    setRecent((l) => (l ? l.filter((x) => x.id !== id) : l));
    try {
      await api.deleteAskHistory(id);
    } catch {
      void loadRecent();
    }
  }

  useEffect(() => {
    end.current?.scrollIntoView({ block: "end", behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  }, [msgs]);

  async function ask(text: string) {
    const question = text.trim();
    if (!question || busy) return;
    setQ("");
    setBusy(true);
    setMsgs((l) => [...l, { q: question }]);
    try {
      const a = await api.ask(question);
      setMsgs((l) => l.map((x, i) => (i === l.length - 1 ? { ...x, a } : x)));
      void loadRecent();
    } catch (e) {
      setMsgs((l) => l.map((x, i) => (i === l.length - 1 ? { ...x, error: e instanceof Error ? e.message : "Não deu certo." } : x)));
    }
    setBusy(false);
  }

  return (
    <div className="flex min-h-[calc(100dvh-8rem)] flex-col">
      <PageHeader title="Perguntar" sub="Escopo: todas as suas reuniões" action={msgs.length > 0 ? <Button variant="secondary" disabled={busy} onClick={() => setMsgs([])}><PlusIcon className="size-4" /> Nova conversa</Button> : undefined} />
      <div className="mx-auto w-full max-w-[820px] flex-1">
        {msgs.length === 0 && (
          <div className="py-6">
            <h2 className="text-[16px] font-semibold">O que você quer saber?</h2>
            <p className="mt-1 text-[13px] text-ink-2">Pergunte sobre qualquer reunião. A resposta vem com o trecho e o minuto de origem.</p>
            <SectionLabel className="mb-2 mt-6">Experimente perguntar</SectionLabel>
            <ul className="grid gap-2 sm:grid-cols-2">
              {SUGGESTIONS.map((s) => (
                <li key={s}>
                  <button type="button" onClick={() => void ask(s)} className="flex h-full w-full items-start gap-2.5 rounded-lg border border-line bg-white p-3.5 text-left text-[13px] font-medium transition-colors hover:bg-bg">
                    <SparkIcon className="mt-px size-4 shrink-0 text-azul" /> {s}
                  </button>
                </li>
              ))}
            </ul>
            {recent && recent.length > 0 && (
              <>
                <SectionLabel className="mb-2 mt-8">Perguntas recentes</SectionLabel>
                <ul className="flex flex-col divide-y divide-line rounded-lg border border-line bg-white">
                  {recent.map((r) => (
                    <li key={r.id} className="flex items-center gap-2 pr-2">
                      <button type="button" onClick={() => setMsgs([{ q: r.question, a: { answer: r.answer, citations: r.citations } }])} className="min-w-0 flex-1 rounded-lg p-3.5 text-left transition-colors hover:bg-bg">
                        <span className="block truncate text-[13px] font-medium">{r.question}</span>
                        <span className="mt-0.5 block text-[12px] text-mute">{when(r.createdAt)}</span>
                      </button>
                      <button type="button" onClick={() => void removeRecent(r.id)} aria-label={`Apagar a pergunta: ${r.question}`} title="Apagar" className="grid size-8 shrink-0 place-items-center rounded-md text-mute transition-colors hover:bg-bg hover:text-ink">
                        <TrashIcon className="size-4" />
                      </button>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </div>
        )}
        <div className="flex flex-col gap-7 pb-6" aria-live="polite">
          {msgs.map((m, i) => (
            <div key={i} className="flex flex-col gap-5">
              <div className="flex gap-3">
                <Avatar letter={initials(name)} speaker={0} size={24} className="!bg-ceu !text-ink" />
                <div className="min-w-0">
                  <p className="text-[13px] font-semibold">Você</p>
                  <p className="mt-1 text-[15px] leading-[1.5]">{m.q}</p>
                </div>
              </div>
              <div className="flex gap-3">
                <span aria-hidden className="grid size-6 shrink-0 place-items-center rounded-md bg-navy"><Logo className="size-4 text-white" listenClassName="text-azul-claro" /></span>
                <div className="min-w-0 flex-1">
                  <p className="text-[13px] font-semibold">Ouvira</p>
                  {m.error ? (
                    <Notice tone="error" className="mt-2">{m.error}</Notice>
                  ) : !m.a ? (
                    <p className="mt-1 flex items-center gap-2 text-[13px] text-mute">
                      <span className="flex gap-1" aria-hidden>
                        {[0, 1, 2].map((k) => <span key={k} className="size-1.5 animate-bounce rounded-full bg-azul motion-reduce:animate-none" style={{ animationDelay: `${k * 0.15}s` }} />)}
                      </span>
                      Procurando nas suas reuniões…
                    </p>
                  ) : (
                    <>
                      <p className="mt-1 whitespace-pre-line text-[14px] leading-[22px]">{m.a.answer}</p>
                      {m.a.citations.length > 0 && (
                        <>
                          <SectionLabel className="mb-2 mt-4">Fontes</SectionLabel>
                          <ul className="flex flex-col gap-2">
                            {m.a.citations.map((c, k) => (
                              <li key={k}>
                                <Link href={`/app/reuniao/?id=${encodeURIComponent(c.meetingId)}&t=${c.startSec}`} className="flex gap-3 rounded-lg border border-line bg-white p-3 transition-colors hover:bg-bg">
                                  <span className="grid size-5 shrink-0 place-items-center rounded bg-azul-soft text-[12px] font-semibold text-azul">{k + 1}</span>
                                  <span className="min-w-0">
                                    <span className="block text-[13px] font-semibold text-azul-2">{c.meetingTitle} · {clock(c.startSec)}</span>
                                    <span className="mt-0.5 block text-[13px] text-ink-2">“{c.quote}”</span>
                                  </span>
                                </Link>
                              </li>
                            ))}
                          </ul>
                        </>
                      )}
                    </>
                  )}
                </div>
              </div>
            </div>
          ))}
          <div ref={end} />
        </div>
      </div>
      <div className="sticky bottom-0 mx-auto w-full max-w-[820px] bg-bg pb-4 pt-2">
        <form onSubmit={(e) => { e.preventDefault(); void ask(q); }} className="flex items-center gap-2 rounded-lg border border-track bg-white p-2 pl-4 focus-within:border-azul focus-within:ring-2 focus-within:ring-azul-soft">
          <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Pergunte algo sobre suas reuniões" aria-label="Sua pergunta" maxLength={500} className="h-8 min-w-0 flex-1 bg-transparent text-[14px] placeholder:text-mute focus:outline-none" />
          <button type="submit" disabled={busy || !q.trim()} aria-label="Perguntar" className="grid size-8 shrink-0 place-items-center rounded-md bg-azul text-white transition-opacity hover:bg-azul-2 disabled:opacity-40">
            <SendIcon className="size-4" />
          </button>
        </form>
        <p className="mt-2 text-[12px] text-mute">As respostas usam apenas o conteúdo das suas reuniões e sempre indicam a fonte.</p>
      </div>
    </div>
  );
}
