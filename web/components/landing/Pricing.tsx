"use client";

import { useState } from "react";
import { PLAN_CATALOG, PLAN_FEATURES, brl, priceOf } from "@/lib/plans";
import type { BillingInterval } from "@/lib/types";
import { cx } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";
import { H2, Tag } from "./ui";

const PERIODS: { id: BillingInterval; label: string }[] = [
  { id: "mensal", label: "Mensal" },
  { id: "anual", label: "Anual" },
];

/** Planos e preços em reais, por pessoa por mês. Os valores vêm de lib/plans.ts (os mesmos de GET /api/plans). */
export function Pricing() {
  const [interval, setInterval] = useState<BillingInterval>("anual");
  return (
    <section id="planos" aria-labelledby="planos-titulo" className="scroll-mt-24 px-4 pt-20 lg:px-16 lg:pt-32">
      <div className="mx-auto max-w-[1312px]">
        <Reveal className="text-center">
          <Tag>Planos</Tag>
          <H2 id="planos-titulo" className="mt-5 lg:mt-8">
            Comece de graça. <span className="lg:block">Pague só se precisar de mais.</span>
          </H2>
          <p className="mx-auto mt-4 max-w-[560px] text-[15px] leading-[1.5] text-ardosia lg:text-[18px]">
            Sem cartão no plano Grátis. Preços em reais, por pessoa por mês, e você cancela quando quiser.
          </p>
          <div role="radiogroup" aria-label="Forma de cobrança" className="mt-7 inline-flex rounded-full border-[1.2px] border-navy p-1">
            {PERIODS.map((p) => (
              <button
                key={p.id}
                type="button"
                role="radio"
                aria-checked={interval === p.id}
                onClick={() => setInterval(p.id)}
                className={cx("h-9 rounded-full px-5 text-[14px] font-semibold transition-colors duration-200", interval === p.id ? "bg-navy text-white" : "text-navy hover:bg-nevoa")}
              >
                {p.label}
                {p.id === "anual" && <span className={cx("ml-2 text-[12px] font-semibold", interval === "anual" ? "text-azul-claro" : "text-azul")}>até 25% menos</span>}
              </button>
            ))}
          </div>
        </Reveal>

        <ul className="mt-9 grid gap-4 sm:grid-cols-2 lg:mt-12 lg:grid-cols-4 lg:gap-5">
          {PLAN_CATALOG.map((p, i) => {
            const free = p.code === "FREE";
            const featured = p.code === "PRO";
            return (
              <Reveal as="li" key={p.code} delay={i * 80} className={cx("flex flex-col rounded-[26px] p-6 lg:rounded-[30px] lg:p-7", featured ? "bg-navy text-white" : "bg-nevoa")}>
                <div className="flex items-center justify-between gap-2">
                  <h3 className="font-display text-[26px] font-extrabold tracking-[-0.03em]">{p.name}</h3>
                  {featured && <span className="rounded-full bg-azul px-3 py-1 text-[12px] font-semibold text-white">Mais escolhido</span>}
                </div>
                <p className="mt-5 flex items-baseline gap-1.5">
                  <span className="whitespace-nowrap font-display text-[44px] font-extrabold leading-none tracking-[-0.04em]">{free ? "R$ 0" : brl(priceOf(p, interval))}</span>
                  <span className={cx("text-[13px]", featured ? "text-sobre-navy" : "text-ardosia")}>{free ? "para sempre" : "por pessoa/mês"}</span>
                </p>
                <p className={cx("mt-1.5 min-h-[20px] text-[13px]", featured ? "text-sobre-navy" : "text-ardosia")}>
                  {free ? "Sem cartão" : interval === "anual" ? `cobrado por ano · ${brl(p.priceMonthlyCents)} no mensal` : "cobrado todo mês"}
                </p>
                <ul className="mt-6 flex-1 space-y-2.5">
                  {PLAN_FEATURES[p.code].map((f) => (
                    <li key={f} className={cx("flex gap-2.5 text-[14px] leading-[1.4]", featured ? "text-white" : "text-navy")}>
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2.6} strokeLinecap="round" strokeLinejoin="round" aria-hidden className={cx("mt-0.5 size-4 shrink-0", featured ? "text-azul-claro" : "text-azul")}>
                        <path d="M5 12.5l4.5 4.5L19 7.5" />
                      </svg>
                      {f}
                    </li>
                  ))}
                </ul>
                <a
                  href="#lista"
                  className={cx(
                    "ld-btn mt-7 inline-flex h-12 items-center justify-center rounded-full text-[15px] font-semibold",
                    featured ? "bg-azul text-white hover:bg-azul-2 active:bg-azul-3" : free ? "bg-navy text-white hover:bg-navy-2 active:bg-navy-3" : "border-[1.2px] border-navy bg-white text-navy hover:bg-soft",
                  )}
                >
                  {free ? "Começar grátis" : `Quero o ${p.name}`}
                </a>
              </Reveal>
            );
          })}
        </ul>
        <p className="mx-auto mt-6 max-w-[760px] text-center text-[13px] leading-[1.5] text-ardosia lg:text-[14px]">
          O áudio fica guardado por 7 dias no Grátis e por 1 ano nos planos pagos, e você pode apagar quando quiser. Ouvir o áudio de novo é do plano Pro. Estamos em beta fechado: entre na lista de espera para ganhar acesso.
        </p>
      </div>
    </section>
  );
}
