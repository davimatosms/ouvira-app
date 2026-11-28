import type { ReactNode } from "react";
import { SPEAKERS } from "@/lib/tokens";
import { CheckIcon, LinesIcon, LinkIcon, TaskIcon } from "../ui/icons";
import { Avatar, Chip, Eyebrow, SectionTitle, cx } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";

function FCard({ title, text, children, className, delay = 0 }: { title: string; text: string; children: ReactNode; className?: string; delay?: number }) {
  return (
    <Reveal delay={delay} className="h-full">
      <article className={cx("h-full rounded-[24px] border border-line bg-white p-6 shadow-soft transition-[transform,box-shadow] duration-500 [transition-timing-function:var(--ease-soft)] hover:-translate-y-1.5 hover:shadow-card lg:p-7", className)}>
        <h3 className="text-[22px] font-extrabold tracking-[-0.02em]">{title}</h3>
        <p className="mt-3 max-w-[520px] text-[15.5px] leading-[1.5] text-ink-2">{text}</p>
        <div className="mt-6">{children}</div>
      </article>
    </Reveal>
  );
}

function Speakers() {
  return (
    <ul aria-hidden className="space-y-2">
      {[
        ["Ana", 0, "Fechamos pra dia 15?"],
        ["Marcos", 1, "Dá, só falta o contrato."],
        ["Júlia", 2, "Eu aviso o suporte."],
      ].map(([n, c, t]) => (
        <li key={n as string} className="flex h-[34px] items-center gap-2.5 rounded-full pl-2 pr-3 text-[13.5px]" style={{ background: `color-mix(in srgb, ${SPEAKERS[c as number]} 10%, transparent)` }}>
          <Avatar letter={(n as string)[0]} speaker={c as number} size={22} />
          <span className="truncate">
            <b style={{ color: SPEAKERS[c as number] }}>{n}</b> <span className="ml-1.5">{t}</span>
          </span>
        </li>
      ))}
    </ul>
  );
}

function Summary() {
  const rows = [
    { l: "Resumo em poucas linhas", bg: "bg-terra-soft text-terra", i: <LinesIcon className="size-[18px]" /> },
    { l: "Decisões com ✓", bg: "bg-ok-soft text-ok", i: <CheckIcon className="size-[18px]" /> },
    { l: "Tarefas com dono e prazo", bg: "bg-[#EDE9FE] text-spk-3", i: <TaskIcon className="size-[18px]" /> },
  ];
  return (
    <ul className="space-y-2.5">
      {rows.map((r) => (
        <li key={r.l} className="flex items-center gap-3.5 text-[15px] font-semibold">
          <span aria-hidden className={cx("grid size-[26px] place-items-center rounded-lg", r.bg)}>
            {r.i}
          </span>
          {r.l}
        </li>
      ))}
    </ul>
  );
}

function Ask() {
  return (
    <div aria-hidden>
      <p className="inline-block rounded-full bg-sand px-[18px] py-2 text-[14px] font-medium">O que decidimos sobre o prazo?</p>
      <div className="ml-auto mt-3 w-[calc(100%-36px)] rounded-[18px] border border-terra-line bg-[#FFF1E6] p-[18px] sm:w-[calc(100%-92px)]">
        <p className="text-[14.5px] font-medium leading-[1.4]">Lançamento no dia 15, com revisão do contrato antes.</p>
        <Chip className="mt-3 h-6 border-terra-line px-3 text-[11.5px] font-bold text-terra-dark">Planejamento · 00:12:04</Chip>
      </div>
    </div>
  );
}

function Share() {
  return (
    <div aria-hidden>
      <div className="flex h-[46px] items-center gap-2.5 rounded-full bg-sand px-4 text-terra">
        <LinkIcon className="size-[18px]" />
        <span className="truncate text-[14px] font-semibold text-ink-2">ouvira.app/r/8fK2m</span>
      </div>
      <span className="mt-3.5 inline-flex h-[38px] w-[100px] items-center justify-center rounded-full bg-[linear-gradient(180deg,#CE4C15,#B53A08)] text-[14px] font-bold text-white">Copiar</span>
    </div>
  );
}

function Models() {
  const items = [
    ["Daily", "#FFEDD5"],
    ["1:1", "#CCFBF1"],
    ["Entrevista", "#EDE9FE"],
    ["Aula", "#FEF3C7"],
    ["Cliente", "#DBEAFE"],
  ];
  return (
    <ul aria-label="Tipos de reunião" className="flex flex-wrap gap-2.5">
      {items.map(([t, bg]) => (
        <li key={t}>
          <Chip className="h-[34px] border-line px-5 text-[14px]" style={{ background: bg }}>
            {t}
          </Chip>
        </li>
      ))}
    </ul>
  );
}

export function Features() {
  return (
    <section id="recursos" aria-labelledby="recursos-titulo" className="px-5 py-[72px] lg:py-[84px]">
      <Reveal className="text-center">
        <Eyebrow>Recursos</Eyebrow>
        <SectionTitle className="mt-[22px]">
          <span id="recursos-titulo">
            Tudo o que você <br className="sm:hidden" />
            precisaria anotar.
          </span>
        </SectionTitle>
      </Reveal>
      <div className="mx-auto mt-14 flex max-w-[1240px] flex-col gap-5 lg:mt-[70px]">
        <div className="grid gap-5 md:grid-cols-2 lg:grid-cols-[660fr_560fr] lg:[&>*]:min-h-[290px]">
          <FCard title="Quem falou o quê" text="Cada fala tem nome, cor e horário. Você lê a conversa como ela aconteceu.">
            <Speakers />
          </FCard>
          <FCard title="Resumo, decisões e tarefas" text="O que importa, separado do que foi só conversa." delay={100}>
            <Summary />
          </FCard>
        </div>
        <div className="grid gap-5 md:grid-cols-2 lg:grid-cols-[510fr_345fr_345fr] lg:[&>*]:min-h-[340px] md:[&>*:first-child]:col-span-2 lg:[&>*:first-child]:col-span-1">
          <FCard title="Pergunte às suas reuniões" text="Pergunte em português e receba a resposta com o trecho original.">
            <Ask />
          </FCard>
          <FCard title="Link para compartilhar" text="Quem não tem conta lê o resumo." delay={100}>
            <Share />
          </FCard>
          <FCard title="Modelos por reunião" text="Resumo sob medida para cada tipo." delay={200}>
            <Models />
          </FCard>
        </div>
      </div>
    </section>
  );
}
