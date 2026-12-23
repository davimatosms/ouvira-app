"use client";

import { m, AnimatePresence } from "motion/react";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { cx } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { api } from "@/lib/api";
import { EXTENSION_URL } from "@/lib/extension";
import { EASE_SOFT } from "@/lib/tokens";
import { ONBOARDING_SKIP_KEY, useApp } from "./AppProvider";
import { LockIcon } from "@/components/ui/icons";
import { BetaPill } from "./InviteViews";
import { OnboardingConnections, clearOnboardingReturn } from "./OnboardingConnections";
import { FileIcon, MicIcon, SearchIcon, SparkIcon, UploadIcon } from "./icons";
import { Button, Notice, inputClass } from "./ui";
import { SEM_EXTENSAO, useMedia } from "./useMedia";

const GROUP_URL = process.env.NEXT_PUBLIC_BETA_GROUP_URL;
/** Passo de conexões (agendas e integrações) e o último passo (áudio e aviso aos participantes). */
const CONNECT = 2;
const LAST = 3;
const MESSAGE = "Oi, pessoal! Vou gravar esta reunião para gerar a transcrição e o resumo com a Ouvira. O áudio e o texto ficam só comigo. Alguém se opõe?";

export function Welcome() {
  const router = useRouter();
  /** Marca as boas-vindas como feitas na conta (para não abrirem de novo) e segue para o app. */
  async function finish(record: boolean) {
    try {
      await api.completeOnboarding();
      await refreshMe();
    } catch {
      // Sem rede ou erro da API: segue mesmo assim nesta aba; as boas-vindas voltam no próximo login.
      sessionStorage.setItem(ONBOARDING_SKIP_KEY, "1");
    }
    router.push("/app/");
    if (record) openRecord();
  }
  const { me, setName, openRecord, refreshMe } = useApp();
  const celular = useMedia(SEM_EXTENSAO);
  const comExtensao = !!EXTENSION_URL && !celular;
  const [step, setStep] = useState(0);
  const [name, setNameLocal] = useState(me?.name ?? "");
  const [saving, setSaving] = useState(false);
  const [copied, setCopied] = useState(false);
  const [agreed, setAgreed] = useState(false);

  // Volta do OAuth (Agenda ou Integrações) ou link da Conta: abre direto no passo de conexões.
  useEffect(() => {
    const passo = new URLSearchParams(window.location.search).get("passo");
    clearOnboardingReturn();
    if (passo === "conexoes") queueMicrotask(() => setStep(CONNECT));
  }, []);

  async function next() {
    if (step === 0) {
      setSaving(true);
      try {
        await api.updateName(name.trim());
        setName(name.trim());
      } catch {
        /* segue mesmo assim: dá para ajustar na Conta */
      }
      setSaving(false);
    }
    setStep((s) => s + 1);
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(MESSAGE);
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
    } catch {
      setCopied(false);
    }
  }

  const benefits = [
    { Icon: FileIcon, t: "Separa quem falou", d: "Um nome e uma cor para cada voz." },
    { Icon: SparkIcon, t: "Resume e lista tarefas", d: "Decisões e responsáveis, sem ninguém anotar." },
    { Icon: SearchIcon, t: "Acha o que foi dito", d: "Clique numa fala e vá direto ao trecho." },
  ];
  const STEPS = ["O que a Ouvira faz", "Sua primeira reunião", "Conecte suas ferramentas", "Seu áudio fica com você"];

  return (
    <main className="relative grid min-h-dvh place-items-center bg-bg px-4 pb-10 pt-24">
      <Logo variant="completo" title="Ouvira" className="absolute left-4 top-6 h-7 w-auto text-ink sm:left-10 sm:top-8" />
      <div className="w-full max-w-[600px]">
        <p className="mb-4 text-center text-[12px] font-bold uppercase tracking-[0.12em] text-azul-2" aria-live="polite">
          Passo {step + 1} de {STEPS.length} · {STEPS[step]}
        </p>
        <div className="mb-6 flex justify-center gap-2" aria-hidden>
          {STEPS.map((_, i) => (
            <span key={i} className={cx("h-1.5 w-12 rounded-full transition-colors duration-500", i <= step ? "bg-azul" : "bg-line")} />
          ))}
        </div>
        <div className="rounded-lg border border-line bg-white p-6 sm:p-10">
          <AnimatePresence mode="wait">
            <m.div key={step} initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -24 }} transition={{ duration: 0.35, ease: EASE_SOFT }}>
              {step === 0 && (
                <>
                  <div className="text-center">
                    <BetaPill>Bem-vindo ao beta</BetaPill>
                    <h1 className="font-display text-[28px] font-extrabold leading-[1.15] tracking-[-0.035em]">Você grava. A Ouvira escreve.</h1>
                    <p className="mx-auto mt-2 max-w-[440px] text-[15px] leading-[1.5] text-ink-2">Transcrição em português, cada falante com um nome, resumo, decisões e tarefas.</p>
                  </div>
                  <label className="mt-6 block">
                    <span className="mb-2 block text-[14px] font-bold">Como podemos te chamar?</span>
                    <input value={name} onChange={(e) => setNameLocal(e.target.value)} autoComplete="given-name" placeholder="Seu nome" maxLength={80} className={inputClass} />
                  </label>
                  <ul className="mt-6 flex flex-col gap-4">
                    {benefits.map(({ Icon, t, d }) => (
                      <li key={t} className="flex items-start gap-3.5">
                        <span className="grid size-10 shrink-0 place-items-center rounded-md bg-azul-soft text-azul"><Icon className="size-5" /></span>
                        <div>
                          <p className="text-[15px] font-bold">{t}</p>
                          <p className="text-[14px] text-ink-2">{d}</p>
                        </div>
                      </li>
                    ))}
                  </ul>
                </>
              )}
              {step === 1 && (
                <>
                  <h1 className="font-display text-[28px] font-extrabold leading-[1.15] tracking-[-0.035em]">Como gravar sua primeira reunião</h1>
                  <p className="mt-2 text-[15px] leading-[1.5] text-ink-2">
                    {EXTENSION_URL
                      ? "O jeito principal é a extensão do Chrome: você grava, clica em parar e a reunião já vai para a sua conta, sem enviar nada."
                      : "Chame o assistente para uma reunião do Meet ou do Teams, ou importe o arquivo de áudio de uma gravação."}
                  </p>
                  <div className={cx("mt-6 flex gap-3", comExtensao ? "flex-col" : "flex-col-reverse")}>
                    <div className={cx("flex gap-4 rounded-[18px] p-5", comExtensao ? "border border-azul-line bg-azul-soft" : "border border-line")}>
                      <MicIcon className={cx("size-7 shrink-0", comExtensao ? "text-azul" : "text-ink-2")} />
                      <div>
                        <p className="text-[16px] font-bold">Gravar com a extensão</p>
                        <p className="mt-1 text-[14px] text-ink-2">
                          {EXTENSION_URL
                            ? "Abra o Meet, o Teams ou o Zoom, clique na extensão e, no fim, em Parar. A Ouvira transcreve e resume sozinha, sem bot na chamada."
                            : EXTENSION_URL
                              ? "Funciona só no Chrome do computador."
                              : "Em breve na Chrome Web Store. Ela grava o Meet, o Teams ou o Zoom e manda a reunião direto para a sua conta."}
                        </p>
                        {comExtensao ? (
                          <a href={EXTENSION_URL} target="_blank" rel="noopener noreferrer" className="mt-2 inline-block text-[14px] font-semibold text-azul underline">Instalar a extensão</a>
                        ) : null}
                      </div>
                    </div>
                    <div className={cx("flex gap-4 rounded-[18px] p-5", comExtensao ? "border border-line" : "border border-azul-line bg-azul-soft")}>
                      <UploadIcon className={cx("size-7 shrink-0", comExtensao ? "text-ink-2" : "text-azul")} />
                      <div className="min-w-0 flex-1">
                        <p className="text-[16px] font-bold">{comExtensao ? "Já tem um arquivo? Importe" : "Importe o áudio da reunião"}</p>
                        <p className="mt-1 text-[14px] text-ink-2">MP3, M4A, WAV, WEBM, OGG ou MP4. Até 2 h e 500 MB.</p>
                      </div>
                    </div>
                  </div>
                  <Notice tone="info" className="mt-4">Dica: avise quem está na reunião antes de gravar. Tem uma mensagem pronta no último passo.</Notice>
                </>
              )}
              {step === CONNECT && (
                <>
                  <h1 className="font-display text-[28px] font-extrabold leading-[1.15] tracking-[-0.035em]">Conecte suas ferramentas</h1>
                  <p className="mt-2 text-[15px] leading-[1.5] text-ink-2">Com a agenda conectada, a Ouvira sabe das suas reuniões. Com as integrações, o resumo e as tarefas vão direto para onde você já trabalha. Dá para conectar mais de uma conta e fazer isso depois.</p>
                  <OnboardingConnections />
                </>
              )}
              {step === LAST && (
                <div className="text-center">
                  <span className="mx-auto mb-5 grid size-16 place-items-center rounded-full bg-azul-soft text-azul"><LockIcon className="size-7" /></span>
                  <h1 className="font-display text-[26px] font-extrabold leading-[1.15] tracking-[-0.035em]">Seu áudio fica guardado no seu perfil</h1>
                  <p className="mx-auto mt-2 max-w-[460px] text-[15px] leading-[1.5] text-ink-2">Fica 7 dias no plano Grátis e 1 ano nos planos pagos, que também deixam você ouvir a reunião de novo, no trecho exato de cada fala. Você apaga o áudio quando quiser. Nada treina IA sem a sua autorização.</p>
                  <div className="mt-5 rounded-lg border border-line bg-sand p-4 text-left text-[14px] leading-[1.5] text-ink-2">
                    <p className="font-bold text-ink">Mensagem para os participantes</p>
                    <p className="mt-1">“{MESSAGE}”</p>
                    <Button variant="secondary" size="sm" className="mt-3" onClick={() => void copy()}>{copied ? "Copiado!" : "Copiar mensagem"}</Button>
                  </div>
                  <label className="mt-5 flex cursor-pointer items-start gap-3 text-left text-[15px] font-medium">
                    <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} className="mt-0.5 size-5 shrink-0 accent-azul" />
                    Vou avisar os participantes antes de gravar
                  </label>
                </div>
              )}
            </m.div>
          </AnimatePresence>
          {step < LAST ? (
            <div className="mt-8 flex items-center justify-between gap-3">
              {step > 0 ? <Button variant="ghost" size="lg" onClick={() => setStep((s) => s - 1)}>Voltar</Button> : <span />}
              <div className="flex items-center gap-2">
                {step === CONNECT && <Button variant="ghost" size="lg" onClick={() => setStep(LAST)}>Pular por agora</Button>}
                <Button size="lg" onClick={() => void next()} disabled={saving || (step === 0 && !name.trim())}>
                  Continuar
                </Button>
              </div>
            </div>
          ) : (
            <div className="mt-6 flex flex-col items-center gap-3">
              <Button size="lg" className="w-full" disabled={!agreed} onClick={() => void finish(true)}>
                <MicIcon className="size-5" /> Gravar minha primeira reunião
              </Button>
              <div className="flex w-full items-center justify-between">
                <Button variant="ghost" onClick={() => setStep(CONNECT)}>Voltar</Button>
                <button type="button" onClick={() => void finish(false)} className="rounded-md text-[14px] font-semibold text-ink-2 hover:underline">Ir para minhas reuniões</button>
              </div>
            </div>
          )}
        </div>
        {GROUP_URL && (
          <div className="mt-4 flex flex-col items-start gap-3 rounded-lg border border-azul-line bg-azul-soft p-4 sm:flex-row sm:items-center sm:justify-between">
            <p className="text-[14px] leading-[1.5] text-ink-2">Entre no grupo do beta no WhatsApp para falar direto com o desenvolvedor.</p>
            <a href={GROUP_URL} target="_blank" rel="noopener noreferrer" className="shrink-0 rounded-full bg-azul px-4 py-2 text-[14px] font-bold text-white hover:opacity-90">Entrar no grupo do WhatsApp</a>
          </div>
        )}
      </div>
    </main>
  );
}
