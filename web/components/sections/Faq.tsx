"use client";

import { m, AnimatePresence } from "motion/react";
import { useState } from "react";
import { usePrefersReducedMotion } from "../../lib/useReducedMotion";
import { PlusIcon } from "../ui/icons";
import { Eyebrow, SectionTitle, cx } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";

const FAQ = [
  { q: "É de graça?", a: "Sim, durante o beta. A capacidade é limitada, então as vagas entram aos poucos: deixe seu e-mail na lista de espera e avisamos quando abrir." },
  { q: "Precisa de bot na reunião?", a: "Não. A extensão do Chrome grava o áudio da aba do Meet ou do Teams e ninguém novo entra na sua call. Você também pode enviar um arquivo de áudio depois." },
  { q: "Funciona com Zoom?", a: "Por upload. A extensão cobre Meet e Teams; no Zoom, grave a reunião e envie o arquivo de áudio para a Ouvira." },
  { q: "Quanto tempo leva?", a: "Alguns minutos. Se a cota diária de processamento já tiver acabado, sua reunião entra na fila e sai no dia seguinte. Pode fechar a aba: avisamos por e-mail quando o resumo estiver pronto." },
  { q: "Meus dados estão seguros?", a: "O áudio é apagado depois do processamento e a transcrição fica só no seu perfil. Nada é usado para treinar IA, e você pode pedir exportação ou exclusão dos dados, como manda a LGPD." },
  { q: "Preciso avisar os participantes?", a: "Sim, quem grava precisa avisar (e, em muitos casos, é uma obrigação). A extensão oferece uma mensagem pronta para colar no chat da reunião." },
];

export function Faq() {
  const [open, setOpen] = useState<number | null>(0);
  const reduced = usePrefersReducedMotion();
  const breathe = reduced ? undefined : { y: [0, -6, 0] };
  const Guara = ({ w, h, className }: { w: number; h: number; className: string }) => (
    <m.div aria-hidden animate={breathe} transition={{ duration: 5, repeat: Infinity, ease: "easeInOut" }} className={className}>
      {/* eslint-disable-next-line @next/next/no-img-element */}
      <img src="/mascote-guara-sentado.webp" alt="" width={w} height={h} loading="lazy" decoding="async" className="block h-auto w-full" />
    </m.div>
  );

  return (
    <section id="duvidas" aria-labelledby="faq-titulo" className="px-5 py-[72px] lg:py-[84px]">
      <Reveal className="text-center">
        <Guara w={56} h={82} className="mx-auto mb-4 w-14 xl:hidden" />
        <Eyebrow>Dúvidas</Eyebrow>
        <SectionTitle className="mt-[22px]">
          <span id="faq-titulo">
            Perguntas <br className="sm:hidden" />
            frequentes
          </span>
        </SectionTitle>
      </Reveal>
      <div className="mx-auto mt-12 relative max-w-[780px] space-y-3.5 lg:mt-[56px]">
        <Guara w={190} h={278} className="pointer-events-none absolute right-full top-0 mr-8 hidden w-[190px] xl:block" />
        {FAQ.map((f, i) => {
          const isOpen = open === i;
          return (
            <Reveal key={f.q} delay={i * 60}>
              <div className={cx("rounded-[18px] border bg-white transition-[border-color,box-shadow] duration-500 [transition-timing-function:var(--ease-soft)]", isOpen ? "border-[#F3C9A8] shadow-soft" : "border-line hover:border-[#D6D3D1]")}>
                <h3>
                  <button
                    type="button"
                    id={`faq-b-${i}`}
                    aria-expanded={isOpen}
                    aria-controls={`faq-p-${i}`}
                    onClick={() => setOpen(isOpen ? null : i)}
                    className="flex w-full items-center justify-between gap-4 rounded-[18px] px-5 py-[19px] text-left text-[16px] font-bold sm:px-8 sm:text-[18px]"
                  >
                    {f.q}
                    <span aria-hidden className={cx("grid size-[30px] shrink-0 place-items-center rounded-full transition-[background-color,color,transform] duration-500 [transition-timing-function:var(--ease-soft)]", isOpen ? "rotate-[135deg] bg-terra-soft text-terra" : "bg-sand text-ink-2")}>
                      <PlusIcon className="size-4" />
                    </span>
                  </button>
                </h3>
                <AnimatePresence initial={false}>
                  {isOpen && (
                    <m.div
                      id={`faq-p-${i}`}
                      role="region"
                      aria-labelledby={`faq-b-${i}`}
                      initial={{ height: 0, opacity: 0 }}
                      animate={{ height: "auto", opacity: 1 }}
                      exit={{ height: 0, opacity: 0 }}
                      transition={{ duration: 0.5, ease: [0.22, 1, 0.36, 1] }}
                      className="overflow-hidden"
                    >
                      <p className="px-5 pb-6 text-[15.5px] leading-[1.5] text-ink-2 sm:px-8">{f.a}</p>
                    </m.div>
                  )}
                </AnimatePresence>
              </div>
            </Reveal>
          );
        })}
      </div>
    </section>
  );
}
