"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { api } from "@/lib/api";
import { FEATURES } from "@/lib/features";
import { clock } from "@/lib/format";
import type { Answer } from "@/lib/types";
import { AskIcon, SendIcon, SparkIcon } from "./icons";
import { BrandMark, EmptyState, Notice, PageHeader, SoonBadge, buttonClass } from "./ui";

const SUGGESTIONS = ["O que ficou decidido sobre o prazo do Projeto X?", "Quais tarefas estão com o Carlos?", "Resuma a última reunião com o cliente", "Quem falou sobre orçamento?"];
type Msg = { q: string; a?: Answer; error?: string };

export function AskView() {
  return FEATURES.ask ? <AskChat /> : <AskSoon />;
}

function AskSoon() {
  return (
    <div>
      <PageHeader title="Perguntar" sub="Respostas só com base nas suas reuniões, sempre com o trecho de origem." action={<SoonBadge className="!px-3 !py-1.5 !text-[13px]" />} />
      <EmptyState title="Perguntar chega em breve" text="Logo você vai poder perguntar sobre qualquer reunião e receber a resposta com o trecho de origem. Enquanto isso, o resumo, as decisões e as tarefas de cada reunião já estão prontos.">
        <Link href="/app/" className={buttonClass("primary", "md")}>Ver minhas reuniões</Link>
      </EmptyState>
    </div>
  );
}

function AskChat() {
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [q, setQ] = useState("");
  const [busy, setBusy] = useState(false);
  const end = useRef<HTMLDivElement>(null);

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
    } catch (e) {
      setMsgs((l) => l.map((x, i) => (i === l.length - 1 ? { ...x, error: e instanceof Error ? e.message : "Não deu certo." } : x)));
    }
    setBusy(false);
  }

  return (
    <div className="flex min-h-[calc(100dvh-14rem)] flex-col lg:min-h-[calc(100dvh-8rem)]">
      <PageHeader title="Perguntar" sub="Respostas só com base nas suas reuniões, sempre com o trecho de origem." />
      <div className="flex-1">
        {msgs.length === 0 && (
          <div className="mx-auto max-w-[620px] py-6 text-center">
            <BrandMark size={170} />
            <h2 className="font-display mt-4 text-[24px] font-extrabold tracking-[-0.035em]">O que você quer saber?</h2>
            <p className="mt-2 text-[15px] text-ink-2">Pergunte sobre qualquer reunião. A resposta vem com o trecho de origem.</p>
            <p className="mb-3 mt-8 text-left text-[12px] font-bold uppercase tracking-[0.1em] text-mute">Experimente perguntar</p>
            <ul className="grid gap-3 sm:grid-cols-2">
              {SUGGESTIONS.map((s) => (
                <li key={s}>
                  <button type="button" onClick={() => void ask(s)} className="flex h-full w-full items-start gap-3 rounded-[20px] border border-line bg-white p-4 text-left text-[15px] font-semibold shadow-soft transition-[transform,box-shadow] duration-300 hover:-translate-y-0.5 hover:shadow-card">
                    <SparkIcon className="mt-0.5 size-5 shrink-0 text-azul" /> {s}
                  </button>
                </li>
              ))}
            </ul>
          </div>
        )}
        <div className="mx-auto flex max-w-[780px] flex-col gap-5 pb-4" aria-live="polite">
          {msgs.map((m, i) => (
            <div key={i} className="flex flex-col gap-3">
              <p className="ml-auto max-w-[85%] rounded-[20px] rounded-br-md bg-azul px-5 py-3 text-[15px] font-medium text-white">{m.q}</p>
              {m.error ? (
                <Notice tone="error">{m.error}</Notice>
              ) : !m.a ? (
                <div className="flex items-center gap-3 rounded-[20px] border border-line bg-white p-5">
                  <span className="flex gap-1" aria-hidden>
                    {[0, 1, 2].map((k) => <span key={k} className="size-2 animate-bounce rounded-full bg-azul" style={{ animationDelay: `${k * 0.15}s` }} />)}
                  </span>
                  <div>
                    <p className="text-[15px] font-semibold">Procurando nas suas reuniões…</p>
                    <p className="text-[13px] text-mute">Isso leva alguns segundos</p>
                  </div>
                </div>
              ) : (
                <div className="rounded-[20px] border border-line bg-white p-5 shadow-soft">
                  <p className="text-[16px] leading-[1.65]">{m.a.answer}</p>
                  {m.a.citations.length > 0 && (
                    <>
                      <p className="mb-2 mt-5 text-[12px] font-bold uppercase tracking-[0.1em] text-mute">Baseado em {m.a.citations.length} {m.a.citations.length === 1 ? "reunião" : "reuniões"} · toque numa citação para abrir no horário</p>
                      <ul className="flex flex-col gap-2">
                        {m.a.citations.map((c, k) => (
                          <li key={k}>
                            <Link href={`/app/reuniao/?id=${encodeURIComponent(c.meetingId)}&t=${c.startSec}`} className="block rounded-2xl border border-azul-line bg-azul-soft/50 p-3.5 transition-colors hover:bg-azul-soft">
                              <span className="text-[13px] font-bold text-azul-2">{c.meetingTitle} · {clock(c.startSec)}</span>
                              <span className="mt-0.5 block text-[14px] text-ink-2">“{c.quote}”</span>
                            </Link>
                          </li>
                        ))}
                      </ul>
                    </>
                  )}
                </div>
              )}
            </div>
          ))}
          <div ref={end} />
        </div>
      </div>
      <form onSubmit={(e) => { e.preventDefault(); void ask(q); }} className="sticky bottom-20 mx-auto flex w-full max-w-[780px] items-center gap-2 rounded-full border border-line bg-white p-2 pl-5 shadow-card lg:bottom-6">
        <AskIcon className="size-5 shrink-0 text-dot" />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Pergunte sobre qualquer reunião…" aria-label="Sua pergunta" maxLength={500} className="h-11 min-w-0 flex-1 bg-transparent text-[16px] focus:outline-none" />
        <button type="submit" disabled={busy || !q.trim()} aria-label="Perguntar" className="grid size-11 shrink-0 place-items-center rounded-full bg-azul text-white transition-opacity disabled:opacity-40">
          <SendIcon className="size-5" />
        </button>
      </form>
    </div>
  );
}
