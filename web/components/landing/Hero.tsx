import type { CSSProperties, ReactNode } from "react";
import { WaitlistForm } from "../ui/WaitlistForm";
import { Cloud } from "./Cloud";
import { Parallax } from "./Parallax";
import { CTA_NOTES } from "./data";
import { AppScreen, Check, SummaryCard, TasksCard } from "./product";

const d = (ms: number) => ({ "--d": `${ms}ms` }) as CSSProperties;

/** Card do produto: entra (card-in), anda no parallax (data-px), flutua (ld-float) e fica inclinado (rotate). */
function Floating({ children, className, delay, px, fd, rotate }: { children: ReactNode; className?: string; delay: number; px: number; fd: number; rotate: number }) {
  return (
    <div className={`card-in ${className ?? ""}`} style={d(delay)} data-px={px}>
      <div className="ld-float" style={{ "--fd": `${fd}s`, rotate: `${rotate}deg` } as CSSProperties}>
        {children}
      </div>
    </div>
  );
}

export function Hero() {
  return (
    <section id="topo" aria-labelledby="hero-titulo" className="relative pt-2 lg:pt-4">
      <div aria-hidden className="ld-sky absolute inset-x-2 bottom-[90px] top-2 overflow-hidden rounded-[30px] lg:inset-x-6 lg:bottom-[190px] lg:top-4 lg:rounded-[44px]">
        <Cloud x="-4%" y="12%" s={0.6} dur={70} />
        <Cloud x="78%" y="26%" s={0.55} dur={80} dx={-40} del={20} />
        <Cloud x="-6%" y="64%" s={0.5} dur={60} del={10} />
        <div className="hidden lg:block">
          <Cloud x="6%" y="16%" s={1.2} dur={75} />
          <Cloud x="80%" y="30%" s={1} dur={65} dx={-56} del={30} />
          <Cloud x="88%" y="9%" s={0.6} dur={55} del={12} />
          <Cloud x="3%" y="60%" s={0.8} dur={85} dx={36} del={40} />
          <Cloud x="82%" y="72%" s={0.9} dur={70} dx={-44} del={25} />
        </div>
      </div>

      <div className="relative mx-auto max-w-[1180px] px-5 pt-[104px] text-center lg:pt-[178px]">
        <h1 id="hero-titulo" className="text-balance font-display text-[44px] font-extrabold leading-[1.02] tracking-[-0.045em] text-navy sm:text-[64px] lg:text-[92px] lg:leading-[1.065] lg:tracking-[-0.04em]">
          <span className="hero-in inline-block lg:block" style={d(80)}>
            A reunião acabou.
          </span>{" "}
          <span className="hero-in inline-block lg:block" style={d(170)}>
            O resumo já está pronto.
          </span>
        </h1>
        <p className="hero-in mx-auto mt-5 max-w-[340px] text-[15px] leading-[1.45] text-ardosia sm:max-w-none sm:text-[18px] lg:mt-6 lg:text-[20px]" style={d(260)}>
          Transcrição em português com quem falou o quê, resumo, decisões e tarefas.
        </p>
        <div id="lista" className="hero-in mx-auto mt-7 max-w-[500px] scroll-mt-40 lg:mt-8" style={d(350)}>
          <WaitlistForm inputId="email-hero" />
        </div>
        <ul className="hero-in mx-auto mt-4 flex max-w-[520px] flex-wrap justify-center gap-x-5 gap-y-1.5 text-[12.5px] font-medium text-ardosia lg:max-w-none lg:text-[13.5px]" style={d(440)}>
          {CTA_NOTES.map((n) => (
            <li key={n} className="flex items-center gap-1.5">
              <Check size={16} />
              {n}
            </li>
          ))}
        </ul>
        <p className="hero-in mt-2 text-[12px] text-ardosia lg:text-[13.5px]" style={d(500)}>
          Avisamos quando sua vaga abrir.
        </p>
      </div>

      <Parallax className="relative mx-auto mt-10 overflow-x-clip lg:mt-16">
        <div
          role="img"
          aria-label="Exemplo de reunião pronta na Ouvira: Planejamento do Projeto X, com quem falou o quê, resumo, decisões e tarefas com dono e prazo."
        >
          {/* celular e tablet: só o card do resumo */}
          <Floating className="mx-auto w-[min(322px,calc(100%-68px))] lg:hidden" delay={500} px={16} fd={7} rotate={-3}>
            <SummaryCard className="ld-shadow" />
          </Floating>
          {/* computador: tela do app + cards inclinados */}
          <div className="relative mx-auto hidden h-[580px] max-w-[1392px] lg:block">
            <Floating className="absolute left-1/2 top-0 ml-[-440px]" delay={450} px={16} fd={8} rotate={-2}>
              <div className="h-[557px] w-[880px]">
                <AppScreen className="ld-shadow origin-top-left scale-[0.7333]" />
              </div>
            </Floating>
            <Floating className="absolute left-[calc(50%-628px)] top-[78px] hidden w-[350px] xl:block" delay={560} px={40} fd={6} rotate={-6}>
              <SummaryCard className="ld-shadow-2" />
            </Floating>
            <Floating className="absolute left-[calc(50%+290px)] top-[64px] hidden w-[350px] xl:block" delay={650} px={32} fd={7} rotate={5}>
              <TasksCard className="ld-shadow-2" />
            </Floating>
          </div>
        </div>
      </Parallax>
    </section>
  );
}
