"use client";

import { m, AnimatePresence } from "motion/react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { cx } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { api } from "@/lib/api";
import { EASE_SOFT } from "@/lib/tokens";
import { useApp } from "./AppProvider";
import { AskIcon, ExtensionIcon, FileIcon, SparkIcon, UploadIcon } from "./icons";
import { Button, BrandMark, inputClass } from "./ui";

const MESSAGE = "Oi, pessoal! Vou gravar esta reunião para gerar a transcrição e o resumo com a Ouvira. O áudio é apagado depois do processamento e o texto fica só comigo. Alguém se opõe?";

export function Welcome() {
  const router = useRouter();
  const { me, setName, openUpload } = useApp();
  const [step, setStep] = useState(0);
  const [name, setNameLocal] = useState(me?.name ?? "");
  const [saving, setSaving] = useState(false);
  const [copied, setCopied] = useState(false);
  const [agreed, setAgreed] = useState(false);
  const [notify, setNotify] = useState(false);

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

  const first = name.trim().split(/\s+/)[0];
  const benefits = [
    { Icon: FileIcon, t: "Transcreve e separa quem falou", d: "Em português, com um nome para cada voz." },
    { Icon: SparkIcon, t: "Resume, lista decisões e tarefas", d: "Em segundos, sem ninguém tomando nota." },
    { Icon: AskIcon, t: "Responde sobre o histórico", d: "Pergunte e veja de qual reunião veio a resposta." },
  ];

  return (
    <main className="relative grid min-h-dvh place-items-center bg-bg px-5 pb-10 pt-20">
      <Logo variant="completo" title="Ouvira" className="absolute left-5 top-6 h-7 w-auto text-ink sm:left-10 sm:top-8" />
      <div className="w-full max-w-[600px]">
        <p className="mb-4 text-center text-[13px] font-bold uppercase tracking-[0.14em] text-azul-2" aria-live="polite">
          Passo {step + 1} de 3
        </p>
        <div className="mb-6 flex justify-center gap-2" aria-hidden>
          {[0, 1, 2].map((i) => (
            <span key={i} className={cx("h-1.5 w-12 rounded-full transition-colors duration-500", i <= step ? "bg-azul" : "bg-line")} />
          ))}
        </div>
        <div className="rounded-[28px] border border-line bg-white p-7 shadow-card sm:p-10">
          <AnimatePresence mode="wait">
            <m.div key={step} initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -24 }} transition={{ duration: 0.35, ease: EASE_SOFT }}>
              {step === 0 && (
                <>
                  <BrandMark size={140} />
                  <h1 className="font-display mt-4 text-center text-[28px] font-extrabold tracking-[-0.035em]">{first ? `Bem-vindo à Ouvira, ${first}` : "Bem-vindo à Ouvira"}</h1>
                  <p className="mt-2 text-center text-[15px] text-ink-2">Você grava a reunião. A gente transcreve, resume e organiza.</p>
                  <label className="mt-6 block">
                    <span className="mb-2 block text-[14px] font-bold">Como podemos te chamar?</span>
                    <input value={name} onChange={(e) => setNameLocal(e.target.value)} autoComplete="given-name" placeholder="Seu nome" maxLength={80} className={inputClass} />
                  </label>
                  <ul className="mt-6 flex flex-col gap-4">
                    {benefits.map(({ Icon, t, d }) => (
                      <li key={t} className="flex items-start gap-3.5">
                        <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-azul-soft text-azul"><Icon className="size-5" /></span>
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
                  <h1 className="font-display text-[28px] font-extrabold tracking-[-0.035em]">Avise quem está na reunião</h1>
                  <p className="mt-2 text-[15px] leading-[1.5] text-ink-2">Gravar com ciência de todos evita mal-entendidos. Copie a mensagem e mande antes de começar.</p>
                  <blockquote className="mt-5 rounded-2xl border border-line bg-bg p-5 text-[15px] leading-[1.6]">{MESSAGE}</blockquote>
                  <Button variant="secondary" className="mt-4" onClick={() => void copy()}>
                    {copied ? "Copiado!" : "Copiar mensagem"}
                  </Button>
                  <label className="mt-6 flex cursor-pointer items-start gap-3 text-[15px] font-medium">
                    <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} className="mt-0.5 size-5 accent-azul" />
                    Combinei com os participantes antes de gravar
                  </label>
                  <p className="mt-3 text-[13px] text-mute">Dica: cole a mensagem no convite da reunião ou no chat, no começo da chamada.</p>
                </>
              )}
              {step === 2 && (
                <>
                  <h1 className="font-display text-[28px] font-extrabold tracking-[-0.035em]">Envie seu primeiro áudio</h1>
                  <p className="mt-2 text-[15px] text-ink-2">Escolha um jeito de começar. Dá para fazer o outro depois.</p>
                  <div className="mt-6 grid gap-4 sm:grid-cols-2">
                    <div className="flex flex-col rounded-2xl border border-azul-line bg-azul-soft/40 p-5">
                      <UploadIcon className="size-7 text-azul" />
                      <p className="mt-3 text-[16px] font-bold">Enviar um áudio</p>
                      <p className="mt-1 flex-1 text-[14px] text-ink-2">MP3, WAV, M4A ou MP4, de qualquer reunião gravada.</p>
                      <Button className="mt-4" onClick={() => { router.push("/app/"); openUpload(); }}>Escolher arquivo</Button>
                    </div>
                    <div className="flex flex-col rounded-2xl border border-line p-5">
                      <ExtensionIcon className="size-7 text-ink-2" />
                      <p className="mt-3 text-[16px] font-bold">Instalar a extensão</p>
                      <p className="mt-1 flex-1 text-[14px] text-ink-2">Grave reuniões do Meet direto no Chrome, sem baixar nada.</p>
                      <Button variant="secondary" className="mt-4" onClick={() => setNotify(true)} disabled={notify}>{notify ? "Avisaremos você" : "Avisar quando sair"}</Button>
                    </div>
                  </div>
                </>
              )}
            </m.div>
          </AnimatePresence>
          <div className="mt-8 flex items-center justify-between gap-3">
            {step > 0 ? <Button variant="ghost" onClick={() => setStep((s) => s - 1)}>Voltar</Button> : <span />}
            {step < 2 ? (
              <Button size="lg" onClick={() => void next()} disabled={saving || (step === 0 && !name.trim()) || (step === 1 && !agreed)}>
                Continuar
              </Button>
            ) : (
              <Button size="lg" variant="secondary" onClick={() => router.push("/app/")}>Ir para minhas reuniões</Button>
            )}
          </div>
        </div>
      </div>
    </main>
  );
}
