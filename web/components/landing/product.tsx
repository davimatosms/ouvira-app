import type { CSSProperties } from "react";
import { Logo } from "../ui/Logo";
import { cx } from "../ui/primitives";
import { DECISIONS, LINES, MEETING, META, PARTS, SHARE, SPEAKER_NAMES, SUMMARY, TASKS } from "./data";

/** Peças do produto recriadas das telas do app (decorativas: quem as usa dá o texto alternativo). */

export const SPK = ["#2459E8", "#0F766E", "#7C3AED", "#B45309"];

export function Avatar({ s, size = 32 }: { s: number; size?: number }) {
  return (
    <span
      aria-hidden
      className="inline-grid shrink-0 place-items-center rounded-full font-bold text-white"
      style={{ width: size, height: size, background: SPK[s], fontSize: size * 0.4 }}
    >
      {SPEAKER_NAMES[s].slice(0, 2).toUpperCase()}
    </span>
  );
}

export function Check({ size = 18, className }: { size?: number; className?: string }) {
  return (
    <span aria-hidden className={cx("inline-grid shrink-0 place-items-center rounded-full bg-ld-azul text-white", className)} style={{ width: size, height: size }}>
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={3.4} strokeLinecap="round" strokeLinejoin="round" style={{ width: size * 0.62, height: size * 0.62 }}>
        <path d="M5 12.5l4.5 4.5L19 7.5" />
      </svg>
    </span>
  );
}

function Pill({ children, className }: { children: React.ReactNode; className?: string }) {
  return <span className={cx("inline-flex items-center whitespace-nowrap rounded-full px-2.5 font-semibold", className)}>{children}</span>;
}

/** Linha do tempo de quem falou. Dentro de um <Reveal>, os trechos "tocam" ao entrar na tela (landing.css). */
export function Timeline({ height = 12, legend = true, cursor = true, className }: { height?: number; legend?: boolean; cursor?: boolean; className?: string }) {
  const total = PARTS.reduce((a, [, w]) => a + w, 0);
  return (
    <div className={className}>
      <div className="relative">
        <div className="flex gap-[2px]" style={{ height }}>
          {PARTS.map(([s, w], i) => (
            <i key={i} className="ld-tl-seg block rounded-[4px]" style={{ width: `${(w / total) * 100}%`, background: SPK[s], "--i": i } as CSSProperties} />
          ))}
        </div>
        {cursor && (
          <span aria-hidden className="ld-tl-cursor absolute -top-2 bottom-[-8px] w-[2.5px] rounded-full bg-ld-navy">
            <i className="absolute -left-[3.5px] -top-1.5 size-[9.5px] rounded-full bg-ld-navy" />
          </span>
        )}
      </div>
      {legend && (
        <ul className="mt-3 flex flex-wrap gap-x-5 gap-y-1 text-[13px] font-medium text-ld-ardosia">
          {SHARE.map((p, i) => (
            <li key={i} className="flex items-center gap-1.5">
              <i className="size-2.5 rounded-full" style={{ background: SPK[i] }} />
              {SPEAKER_NAMES[i]} {p}%
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function Line({ i, size = 15 }: { i: number; size?: number }) {
  const l = LINES[i];
  return (
    <div className="flex gap-3">
      <Avatar s={l.s} size={32} />
      <div className="min-w-0">
        <p className="leading-5" style={{ fontSize: size }}>
          <b style={{ color: SPK[l.s] }}>{SPEAKER_NAMES[l.s]}</b>
          <span className="ml-2.5 text-[12px] font-medium text-ld-ardosia">{l.t}</span>
        </p>
        <p className="mt-1 leading-[1.45] text-ld-navy" style={{ fontSize: size }}>
          {l.text}
        </p>
      </div>
    </div>
  );
}

export function SummaryCard({ className, title = true }: { className?: string; title?: boolean }) {
  return (
    <div className={cx("rounded-[22px] bg-white p-6 text-ld-navy", className)}>
      {title && (
        <>
          <div className="flex items-center justify-between gap-3">
            <p className="flex items-center gap-2.5 text-[15px] font-bold">
              <Logo className="size-5 text-ld-navy" listenClassName="text-ld-azul" />
              Resumo da reunião
            </p>
            <Pill className="h-[26px] bg-ld-azul-soft text-[12px] text-ld-azul">Pronta</Pill>
          </div>
          <p className="mt-2.5 text-[13px] font-medium text-ld-ardosia">{MEETING}</p>
        </>
      )}
      <ul className={cx("space-y-2 text-[14px] leading-5", title && "mt-5")}>
        {SUMMARY.map((s) => (
          <li key={s} className="flex gap-3">
            <i className="mt-2 size-1.5 shrink-0 rounded-full bg-ld-navy" />
            {s}
          </li>
        ))}
      </ul>
      <p className="mt-5 text-[13px] font-bold tracking-[0.02em] text-ld-ardosia">Decisões</p>
      <ul className="mt-3 space-y-2.5 text-[14px] font-medium leading-5">
        {DECISIONS.map((s) => (
          <li key={s} className="flex gap-2.5">
            <Check className="mt-px" />
            {s}
          </li>
        ))}
      </ul>
    </div>
  );
}

export function TasksCard({ className, n = 4 }: { className?: string; n?: number }) {
  return (
    <div className={cx("rounded-[22px] bg-white px-4 pb-2 pt-5 text-ld-navy", className)}>
      <p className="flex items-center gap-2.5 px-2 text-[16px] font-bold">
        Tarefas <Pill className="h-[22px] bg-ld-soft text-[12px] text-ld-ardosia">4</Pill>
      </p>
      <ul className="mt-3">
        {TASKS.slice(0, n).map((t) => (
          <li key={t.t} className="flex h-[52px] items-center gap-3 border-t border-ld-linha px-2">
            {t.done ? <Check /> : <i className="size-[18px] shrink-0 rounded-[6px] border-[1.5px] border-ld-ardosia" />}
            <span className={cx("min-w-0 flex-1 truncate text-[14px] font-medium", t.done && "text-ld-ardosia")}>{t.t}</span>
            <Avatar s={t.owner} size={24} />
            <Pill className="h-6 bg-ld-soft text-[11.5px] text-ld-ardosia">{t.due}</Pill>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Tela da reunião no app (1200 × 760), escalada pelo container. Só o menu do MVP: Reuniões e Conta. */
export function AppScreen({ className, style }: { className?: string; style?: CSSProperties }) {
  return (
    <div className={cx("flex h-[760px] w-[1200px] overflow-hidden rounded-[20px] border-[1.5px] border-ld-linha bg-white text-ld-navy", className)} style={style}>
      <aside className="w-[220px] shrink-0 bg-ld-soft px-3.5 pt-6">
        <p className="flex items-center gap-2.5 px-2.5 text-[19px] font-bold">
          <Logo className="size-6 text-ld-navy" listenClassName="text-ld-azul" /> Ouvira
        </p>
        <p className="mt-8 flex h-9 items-center rounded-[10px] border border-ld-linha bg-white px-4 text-[14px] font-semibold">Reuniões</p>
        <p className="mt-2 flex h-9 items-center px-4 text-[14px] font-medium text-ld-ardosia">Conta</p>
      </aside>
      <div className="flex-1 px-8 pt-7">
        <p className="text-[13px] font-medium text-ld-ardosia">Minhas reuniões / {MEETING}</p>
        <p className="mt-5 flex items-center gap-3 text-[28px] font-bold tracking-[-0.02em]">
          {MEETING} <Pill className="h-[26px] bg-ld-azul-soft text-[12px] tracking-normal text-ld-azul">Pronta</Pill>
        </p>
        <p className="mt-1.5 text-[13px] font-medium text-ld-ardosia">{META}</p>
        <Timeline className="mt-5" cursor={false} />
        <div className="mt-7 flex gap-9 border-b border-ld-linha text-[15px]">
          <span className="border-b-[2.5px] border-ld-navy pb-2.5 font-bold">Resumo</span>
          <span className="font-medium text-ld-ardosia">Transcrição</span>
          <span className="font-medium text-ld-ardosia">Tarefas 4</span>
        </div>
        <div className="mt-6 flex gap-8">
          <div className="w-[480px] space-y-5">
            {[0, 1, 2].map((i) => (
              <Line key={i} i={i} />
            ))}
          </div>
          <div className="flex-1 rounded-2xl bg-ld-soft p-6 text-[13.5px] leading-5">
            <p className="text-[16px] font-bold">Resumo</p>
            <ul className="mt-3 space-y-2">
              {SUMMARY.map((s) => (
                <li key={s} className="flex gap-2.5">
                  <i className="mt-2 size-1.5 shrink-0 rounded-full bg-ld-navy" />
                  {s}
                </li>
              ))}
            </ul>
            <p className="mt-4 font-bold text-ld-ardosia">Decisões</p>
            <ul className="mt-2 space-y-2 font-medium">
              {DECISIONS.map((s) => (
                <li key={s} className="flex gap-2.5">
                  <Check size={17} />
                  {s}
                </li>
              ))}
            </ul>
            <p className="mt-4 font-bold text-ld-ardosia">Tarefas</p>
            <ul className="mt-2 space-y-2.5 font-medium">
              {TASKS.slice(0, 3).map((t) => (
                <li key={t.t} className="flex items-center gap-2.5">
                  <i className="size-[15px] rounded-[5px] border-[1.4px] border-ld-ardosia" />
                  <span className="flex-1">{t.t}</span>
                  <Avatar s={t.owner} size={20} />
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>
    </div>
  );
}
