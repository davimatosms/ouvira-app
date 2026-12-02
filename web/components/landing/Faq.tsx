"use client";

import { AnimatePresence, m } from "motion/react";
import { useState } from "react";
import { cx } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";
import { FAQ } from "./data";
import { H2, Tag } from "./ui";

export function Faq() {
  const [open, setOpen] = useState<number | null>(0);
  return (
    <section id="duvidas" aria-labelledby="faq-titulo" className="scroll-mt-24 px-4 pt-20 lg:pt-[120px]">
      <Reveal className="text-center">
        <Tag>Dúvidas</Tag>
        <H2 id="faq-titulo" className="mt-5 lg:mt-7">
          Perguntas <span className="block sm:inline">frequentes</span>
        </H2>
      </Reveal>
      <div className="mx-auto mt-10 max-w-[860px] space-y-2.5 lg:mt-12 lg:space-y-3.5">
        {FAQ.map((f, i) => {
          const isOpen = open === i;
          return (
            <Reveal key={f.q} delay={i * 60}>
              <div className={cx("rounded-[22px] border transition-[background-color,border-color,box-shadow] duration-300 [transition-timing-function:var(--ease-soft)]", isOpen ? "ld-shadow-2 border-ld-linha bg-white" : "border-transparent bg-ld-nevoa hover:bg-ld-soft")}>
                <h3>
                  <button
                    type="button"
                    id={`faq-b-${i}`}
                    aria-expanded={isOpen}
                    aria-controls={`faq-p-${i}`}
                    onClick={() => setOpen(isOpen ? null : i)}
                    className="flex min-h-[64px] w-full items-center justify-between gap-4 rounded-[22px] px-5 py-4 text-left text-[15.5px] font-bold active:scale-[0.995] sm:px-8 sm:text-[18px] lg:min-h-[72px]"
                  >
                    {f.q}
                    <span aria-hidden className={cx("relative grid size-8 shrink-0 place-items-center rounded-full border transition-[background-color,border-color,color] duration-300", isOpen ? "border-ld-azul bg-ld-azul text-white" : "border-ld-linha bg-white text-ld-navy")}>
                      <i className="absolute h-[2.2px] w-3 rounded-full bg-current" />
                      <i className={cx("absolute h-3 w-[2.2px] rounded-full bg-current transition-transform duration-300 [transition-timing-function:var(--ease-soft)]", isOpen && "scale-y-0")} />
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
                      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
                      className="overflow-hidden"
                    >
                      <p className="px-5 pb-6 text-[15px] leading-[1.5] text-ld-ardosia sm:px-8 sm:text-[15.5px]">{f.a}</p>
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
