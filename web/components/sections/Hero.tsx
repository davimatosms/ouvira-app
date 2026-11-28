"use client";

import { m, useMotionValue, useSpring, useTransform, type MotionValue } from "motion/react";
import type { CSSProperties, PointerEvent, ReactNode } from "react";
import { DecisionsCard, ReadyCard, TasksCard, TranscriptCard, UploadCard } from "../product/cards";
import { Chip } from "../ui/primitives";
import { WaitlistForm } from "../ui/WaitlistForm";

const d = (ms: number) => ({ "--d": `${ms}ms` }) as CSSProperties;

/** Camada com parallax leve que segue o mouse. `depth` em px de deslocamento máximo. */
function Parallax({ mx, my, depth, children }: { mx: MotionValue<number>; my: MotionValue<number>; depth: number; children: ReactNode }) {
  const x = useTransform(mx, [-1, 1], [-depth, depth]);
  const y = useTransform(my, [-1, 1], [-depth * 0.8, depth * 0.8]);
  return <m.div style={{ x, y }}>{children}</m.div>;
}

/** Card posicionado (desktop largo): entrada, parallax, flutuação e rotação em camadas separadas. */
function Floating({
  mx,
  my,
  depth,
  rotate,
  delay,
  dur,
  className,
  children,
}: {
  mx: MotionValue<number>;
  my: MotionValue<number>;
  depth: number;
  rotate: number;
  delay: number;
  dur: number;
  className: string;
  children: ReactNode;
}) {
  return (
    <div className={`card-in absolute ${className}`} style={d(delay)}>
      <Parallax mx={mx} my={my} depth={depth}>
        <div className="float" style={{ "--fd": `${dur}s`, "--fdel": `${-delay / 400}s` } as CSSProperties}>
          <div style={{ transform: `rotate(${rotate}deg)` }}>{children}</div>
        </div>
      </Parallax>
    </div>
  );
}

const PLATFORMS = ["Google Meet", "Teams", "Zoom", "Arquivo de áudio"];

export function Hero() {
  const rawX = useMotionValue(0);
  const rawY = useMotionValue(0);
  const mx = useSpring(rawX, { stiffness: 60, damping: 18, mass: 0.6 });
  const my = useSpring(rawY, { stiffness: 60, damping: 18, mass: 0.6 });

  function onMove(e: PointerEvent<HTMLDivElement>) {
    if (e.pointerType !== "mouse") return;
    const r = e.currentTarget.getBoundingClientRect();
    rawX.set(((e.clientX - r.left) / r.width) * 2 - 1);
    rawY.set(((e.clientY - r.top) / r.height) * 2 - 1);
  }
  function onLeave() {
    rawX.set(0);
    rawY.set(0);
  }

  return (
    <section id="topo" aria-labelledby="hero-titulo" className="px-2.5 pt-[88px] min-[1400px]:px-5 lg:pt-[112px]">
      <div
        onPointerMove={onMove}
        onPointerLeave={onLeave}
        className="relative mx-auto max-w-[1400px] overflow-hidden rounded-[32px] border border-line bg-[linear-gradient(180deg,#FFF1E6,#FCF6EE_55%,#F7EEE3)] min-[1400px]:h-[820px] lg:rounded-[36px]"
      >
        {/* grade de pontinhos */}
        <div
          aria-hidden
          className="absolute inset-0 opacity-90"
          style={{ backgroundImage: "radial-gradient(circle, #E7E1D8 1.3px, transparent 1.6px)", backgroundSize: "26px 26px", backgroundPosition: "16px 18px" }}
        />
        {/* halo */}
        <div aria-hidden className="absolute left-1/2 top-[-40px] size-[460px] -translate-x-1/2 rounded-full bg-[radial-gradient(circle,rgba(253,186,116,0.55),rgba(253,186,116,0)_70%)] min-[1400px]:top-[-142px] min-[1400px]:size-[660px]" />
        {/* linhas pontilhadas saindo do centro (desktop largo) */}
        <svg aria-hidden viewBox="0 0 1400 820" className="pointer-events-none absolute left-1/2 top-0 hidden h-[820px] w-[1400px] -translate-x-1/2 min-[1400px]:block">
          {[
            [150, 103],
            [1250, 103],
            [310, 408],
            [1090, 408],
            [700, 28],
            [460, 688],
            [940, 688],
          ].map(([x, y]) => (
            <path key={`${x}-${y}`} d={`M700 218L${x} ${y}`} stroke="#D6A77E" strokeWidth="2.2" strokeLinecap="round" strokeDasharray="1 9" opacity="0.8" />
          ))}
        </svg>

        {/* cards flutuantes (desktop largo) */}
        <div className="hidden min-[1400px]:block" aria-hidden={false}>
          <Floating mx={mx} my={my} depth={14} rotate={-3} delay={1500} dur={8} className="left-[34px] top-[34px]">
            <UploadCard />
          </Floating>
          <Floating mx={mx} my={my} depth={14} rotate={3} delay={1650} dur={7.5} className="right-[34px] top-[34px]">
            <ReadyCard />
          </Floating>
          <Floating mx={mx} my={my} depth={26} rotate={-3} delay={1250} dur={9} className="left-[18px] top-[424px]">
            <TranscriptCard />
          </Floating>
          <Floating mx={mx} my={my} depth={22} rotate={3} delay={1400} dur={8.5} className="right-[18px] top-[428px]">
            <DecisionsCard />
          </Floating>
          <Floating mx={mx} my={my} depth={30} rotate={-2} delay={1550} dur={9.5} className="right-[18px] top-[628px]">
            <TasksCard />
          </Floating>
        </div>

        {/* conteúdo central */}
        <div className="relative z-10 flex flex-col items-center px-5 pb-12 pt-5 text-center min-[1400px]:block min-[1400px]:h-full min-[1400px]:p-0 min-[1400px]:pt-12">
          <div className="hero-in inline-flex h-9 items-center gap-2.5 rounded-full border border-[#F3C9A8] bg-white px-5 text-[13.5px] font-semibold text-terra-dark min-[1400px]:h-[38px] min-[1400px]:text-[14px]">
            <span aria-hidden className="pulse-dot size-2.5 rounded-full bg-[#16A34A]" />
            Beta gratuito · vagas limitadas
          </div>

          <h1 id="hero-titulo" className="mt-[22px] text-[40px] font-extrabold leading-[46px] tracking-[-0.035em] sm:text-[60px] sm:leading-[66px] lg:text-[72px] lg:leading-[80px] min-[1400px]:mt-5 min-[1400px]:text-[78px] min-[1400px]:leading-[88px] min-[1400px]:tracking-[-0.034em]">
            <span className="hero-in block" style={d(120)}>
              A reunião <br className="sm:hidden" />
              acabou.
            </span>
            <span className="hero-in block text-terra" style={d(300)}>
              O resumo já <br className="sm:hidden" />
              está pronto.
            </span>
          </h1>

          <p className="hero-in mt-5 max-w-[620px] text-[16px] leading-[1.5] text-ink-2 sm:text-[19px] min-[1400px]:mt-[19px] min-[1400px]:max-w-none min-[1400px]:text-[21px]" style={d(500)}>
            Transcrição em português com quem falou o quê, resumo, decisões e tarefas.
            <br className="hidden sm:block" /> Sem bot entrando na sua call.
          </p>

          <div id="lista" className="hero-in mx-auto mt-8 w-full max-w-[520px] scroll-mt-32 min-[1400px]:mt-10" style={d(700)}>
            <WaitlistForm inputId="email-hero" />
            <p className="mt-6 text-[14px] font-medium leading-[1.45] text-ink-2 min-[1400px]:mt-[30px]">
              Sem cartão de crédito. <br className="sm:hidden" />
              Avisamos quando sua vaga abrir.
            </p>
          </div>

          {/* cards empilhados (abaixo de 1400 px) */}
          <div className="hero-in mt-12 flex w-full max-w-[900px] flex-wrap justify-center gap-5 min-[1400px]:hidden" style={d(900)}>
            <div className="float flex w-full justify-center sm:w-auto" style={{ "--fd": "8s" } as CSSProperties}>
              <TranscriptCard className="-rotate-2 text-left sm:w-[420px]" />
            </div>
            <div className="float flex w-full justify-center sm:w-auto" style={{ "--fd": "9s", "--fdel": "-3s" } as CSSProperties}>
              <DecisionsCard className="rotate-2 text-left sm:w-[410px]" />
            </div>
            <div className="hidden w-full justify-center gap-5 text-left md:flex md:flex-wrap">
              <UploadCard className="-rotate-2" />
              <TasksCard className="rotate-1" />
              <ReadyCard className="rotate-2" />
            </div>
          </div>

          {/* plataformas */}
          <div className="hero-in mt-12 flex flex-col items-center min-[1400px]:absolute min-[1400px]:bottom-[46px] min-[1400px]:left-0 min-[1400px]:right-0 min-[1400px]:mt-0" style={d(1000)}>
            <p className="text-[12px] font-bold uppercase tracking-[0.13em] text-mute">Funciona com</p>
            <ul className="mt-3 flex max-w-[290px] flex-wrap justify-center gap-3 min-[1400px]:max-w-none">
              {PLATFORMS.map((p) => (
                <li key={p}>
                  <Chip className="h-11 px-6 text-[14.5px] shadow-soft">{p}</Chip>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>
    </section>
  );
}
