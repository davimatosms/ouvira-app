"use client";

import { m, useScroll, useTransform, type MotionValue } from "motion/react";
import { useRef, type ElementType } from "react";
import { usePrefersReducedMotion } from "@/lib/useReducedMotion";
import { seeded } from "@/lib/tokens";
import { Avatar, CardShell, Chip, Eyebrow, OkDot, SectionTitle } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";

const rnd = seeded(7);
const BARS = Array.from({ length: 52 }, () => [8, 14, 22, 36, 54, 68, 30, 10, 46][Math.floor(rnd() * 9)]);

const NOTES = [
  { t: "quem ia fazer\nisso mesmo?", rot: "-rotate-3", x: -18, cls: "" },
  { t: "ficou pra\nquando?", rot: "rotate-4", x: 0, cls: "mt-3" },
  { t: "já decidimos\nisso?", rot: "-rotate-4", x: 18, cls: "hidden sm:block" },
];

export function BeforeAfter() {
  const ref = useRef<HTMLDivElement>(null);
  const reduced = usePrefersReducedMotion();
  const MDiv = (reduced ? "div" : m.div) as ElementType;
  const MPath = (reduced ? "path" : m.path) as ElementType;
  const { scrollYProgress: p } = useScroll({ target: ref, offset: ["start 0.9", "center 0.5"] });

  const antesOpacity = useTransform(p, [0, 1], [1, 0.62]);
  const antesScale = useTransform(p, [0, 1], [1, 0.965]);
  const antesY = useTransform(p, [0, 1], [0, 10]);
  const depoisOpacity = useTransform(p, [0, 0.55], [0.35, 1]);
  const depoisScale = useTransform(p, [0, 1], [0.93, 1]);
  const depoisY = useTransform(p, [0, 1], [70, 0]);
  const depoisBlur = useTransform(p, [0, 0.55], ["blur(4px)", "blur(0px)"]);
  const arrow = useTransform(p, [0.1, 0.75], [0, 1]);
  const arrowHead = useTransform(p, [0.7, 0.9], [0, 1]);
  const noteDrift = useTransform(p, [0, 1], [0, 1]);

  const arrowOpacity = useTransform(p, [0.05, 0.2], [0, 0.75]);
  const antesStyle = reduced ? undefined : { opacity: antesOpacity, scale: antesScale, y: antesY };
  const depoisStyle = reduced ? undefined : { opacity: depoisOpacity, scale: depoisScale, y: depoisY, filter: depoisBlur };
  const arrowStyle = (pl: MotionValue<number>) => (reduced ? undefined : { pathLength: pl, opacity: arrowOpacity });

  return (
    <section aria-labelledby="antes-depois" className="px-5 py-[72px] lg:py-[85px]">
      <Reveal className="text-center">
        <Eyebrow>Antes e depois</Eyebrow>
        <SectionTitle className="mt-[22px]">
          <span id="antes-depois">
            Uma hora <br className="sm:hidden" />
            de reunião.
            <br />
            Dois minutos <br className="sm:hidden" />
            de leitura.
          </span>
        </SectionTitle>
      </Reveal>

      <div ref={ref} className="mx-auto mt-[88px] flex max-w-[1140px] flex-col items-center lg:mt-[100px] lg:flex-row lg:items-start lg:justify-center">
        {/* ANTES */}
        <MDiv style={antesStyle} className="relative w-full max-w-[500px] -rotate-2 will-change-transform">
          <Chip className="absolute -top-[18px] left-6 z-10 h-9 px-6 text-[14px] text-ink-2 lg:left-10">Antes · 1 h</Chip>
          <CardShell className="h-[330px] p-6 lg:h-[440px] lg:p-7">
            <h3 className="text-[17px] font-extrabold">Reunião de planejamento</h3>
            <p className="mt-1 text-[13px] font-medium text-ink-2">Gravação · 1 h 02 min</p>
            <div className="mt-4 flex h-[120px] items-center justify-between rounded-[14px] border-[1.5px] border-[#EFE8DC] px-[10px] lg:mt-[22px] lg:h-[140px]">
              {BARS.map((h, i) => (
                <span key={i} aria-hidden className={`w-[4.4px] rounded-full bg-dot/85 lg:w-[4.6px] ${i >= 33 ? "hidden lg:block" : ""}`} style={{ height: h }} />
              ))}
            </div>
            <div className="mt-2 flex justify-between px-0.5 text-[12px] font-medium text-mute" aria-hidden>
              <span>00:00</span>
              <span>1:02:14</span>
            </div>
            <div className="mt-3 flex justify-between gap-3 lg:mt-[22px]">
              {NOTES.map((n, i) => (
                <Note key={i} n={n} drift={noteDrift} reduced={!!reduced} />
              ))}
            </div>
          </CardShell>
        </MDiv>

        {/* seta */}
        <svg aria-hidden viewBox="0 0 24 70" className="my-4 h-[70px] w-6 shrink-0 text-terra lg:hidden" fill="none" stroke="currentColor" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round">
          <MPath d="M12 4V66" style={arrowStyle(arrow)} />
          <MPath d="M1 54L12 66L23 54" style={arrowStyle(arrowHead)} />
        </svg>
        <svg aria-hidden viewBox="0 0 140 120" className="mt-[150px] hidden h-[120px] w-[140px] shrink-0 text-terra lg:block" fill="none" stroke="currentColor" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round">
          <MPath d="M18 100C55 0 95 0 128 62" style={arrowStyle(arrow)} />
          <MPath d="M111 50L129 66L106 70" style={arrowStyle(arrowHead)} />
        </svg>

        {/* DEPOIS */}
        <MDiv style={depoisStyle} className="relative w-full max-w-[500px] rotate-2 will-change-transform">
          <Chip className="absolute -top-[18px] right-6 z-10 h-9 border-[#BBF7D0] bg-ok-soft px-6 text-[14px] text-ok lg:right-[10px]">Depois · 2 min</Chip>
          <CardShell className="p-6 lg:p-[30px]">
            <header className="flex items-center gap-3">
              <Avatar letter="O" speaker={0} size={32} />
              <div className="min-w-0 flex-1">
                <h3 className="text-[17px] font-extrabold leading-tight">Resumo da reunião</h3>
                <p className="mt-0.5 text-[13px] font-medium text-ink-2">Planejamento · 28 nov</p>
              </div>
              <Chip className="h-7 border-[#BBF7D0] bg-ok-soft px-4 text-[13px] text-ok">Pronto</Chip>
            </header>
            <h4 className="mt-6 text-[11.5px] font-bold uppercase tracking-[0.12em] text-terra-dark">Resumo</h4>
            <p className="mt-2 text-[14.5px] leading-[1.5]">O time alinhou o lançamento para o dia 15. O contrato precisa de revisão antes, e o suporte será avisado.</p>
            <hr className="my-5 border-line" />
            <h4 className="text-[11.5px] font-bold uppercase tracking-[0.12em] text-terra-dark">Decisões</h4>
            <ul className="mt-3 space-y-2.5">
              {["Lançamento no dia 15", "Revisão do contrato antes"].map((s) => (
                <li key={s} className="flex items-center gap-3 text-[14.5px] font-medium">
                  <OkDot size={18} />
                  {s}
                </li>
              ))}
            </ul>
            <hr className="my-5 border-line" />
            <h4 className="text-[11.5px] font-bold uppercase tracking-[0.12em] text-terra-dark">Tarefas</h4>
            <ul className="mt-3 space-y-2.5">
              {[
                { n: "Marcos", l: "revisar contrato", p: "sex", s: 1 },
                { n: "Júlia", l: "avisar o suporte", p: "hoje", s: 2 },
              ].map((t) => (
                <li key={t.n} className="flex items-center gap-3 text-[14.5px] font-medium">
                  <Avatar letter={t.n[0]} speaker={t.s} size={20} />
                  <span className="flex-1">
                    {t.n} · {t.l}
                  </span>
                  <span className="text-[13px] font-bold text-terra-dark">
                    {t.p}
                  </span>
                </li>
              ))}
            </ul>
          </CardShell>
        </MDiv>
      </div>
    </section>
  );
}


function Note({ n, drift, reduced }: { n: (typeof NOTES)[number]; drift: MotionValue<number>; reduced: boolean }) {
  const x = useTransform(drift, [0, 1], [0, n.x]);
  const Tag = (reduced ? "p" : m.p) as ElementType;
  return (
    <Tag
      style={reduced ? undefined : { x }}
      className={`w-[130px] whitespace-pre-line rounded-md border border-[#FDE68A] bg-[#FEF3C7] px-3.5 py-3 text-[14px] font-semibold leading-[1.3] text-[#78350F] ${n.rot} ${n.cls}`}
    >
      {n.t}
    </Tag>
  );
}
