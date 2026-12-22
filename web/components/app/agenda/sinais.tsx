import type { ReactNode } from "react";
import type { Tipo } from "@/lib/agendaCalendario";
import type { AutoJoinRule, BotStatus } from "@/lib/types";
import { Logo } from "@/components/ui/Logo";
import { cx } from "@/components/ui/primitives";
import { AlertIcon, CheckIcon, ClockIcon, InfoIcon } from "../icons";

/** Chip do robô: rótulo em PT-BR e cor (só tokens da paleta; falantes nunca em azul, mas aqui é ação/estado). */
export const BOT_CHIP: Record<BotStatus, { label: string; cls: string; pulse?: boolean }> = {
  AGENDADO: { label: "Agendado", cls: "bg-neutral-soft text-ink-2" },
  ENTRANDO: { label: "Entrando", cls: "bg-warn-soft text-warn", pulse: true },
  SALA_DE_ESPERA: { label: "Aguardando admissão", cls: "bg-warn-soft text-warn", pulse: true },
  GRAVANDO: { label: "Gravando", cls: "bg-azul-soft text-azul-2", pulse: true },
  PROCESSANDO: { label: "Processando", cls: "bg-azul-soft text-azul-2", pulse: true },
  CONCLUIDO: { label: "Pronta", cls: "bg-ok-soft text-ok" },
  NAO_ADMITIDO: { label: "Não admitido", cls: "bg-err-soft text-err" },
  REMOVIDO: { label: "Removido da chamada", cls: "bg-neutral-soft text-ink-2" },
  OPT_OUT: { label: "Saiu a pedido", cls: "bg-neutral-soft text-ink-2" },
  CANCELADO: { label: "Cancelado", cls: "bg-neutral-soft text-ink-2" },
  LIMITE: { label: "Não entrou", cls: "bg-warn-soft text-warn" },
  ERRO: { label: "Erro", cls: "bg-err-soft text-err" },
};

export function BotChip({ status, className }: { status: BotStatus; className?: string }) {
  const { label, cls, pulse } = BOT_CHIP[status];
  return (
    <span className={cx("inline-flex h-[22px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded px-2.5 text-[12px] font-medium", cls, className)}>
      <span aria-hidden className={cx("size-1.5 rounded-full bg-current", pulse && "animate-pulse motion-reduce:animate-none")} />
      {label}
    </span>
  );
}

/** Reunião na grade: cor do bloco e o nome do estado, que o leitor de tela ouve e a legenda mostra. */
export const TIPOS: Record<Tipo, { rotulo: string; cls: string }> = {
  entra: { rotulo: "Ouvira entra", cls: "border-azul-line bg-azul-soft text-ink" },
  nao: { rotulo: "Não entra", cls: "border-track bg-white text-ink-2" },
  zoom: { rotulo: "Sem suporte (Zoom)", cls: "border-dashed border-mute bg-white text-ink-2" },
  espera: { rotulo: "Entrando", cls: "border-warn-soft bg-warn-soft text-warn" },
  processando: { rotulo: "Processando", cls: "border-azul-line bg-azul-soft text-azul-2" },
  vaga: { rotulo: "Não entrou", cls: "border-warn-soft bg-warn-soft text-warn" },
  gravando: { rotulo: "Gravando", cls: "border-azul bg-azul text-white" },
  pronta: { rotulo: "Gravada", cls: "border-neutral-soft bg-neutral-soft text-ink" },
  erro: { rotulo: "Não gravou", cls: "border-err-soft bg-err-soft text-err" },
};

/** Ícone do estado: a forma muda junto com a cor. `solto`: fora do bloco colorido (celular e legenda). */
export function Sinal({ tipo, solto, className = "size-2.5" }: { tipo: Tipo; solto?: boolean; className?: string }) {
  const c = cx("shrink-0", className);
  switch (tipo) {
    case "entra":
      return <Logo className={cx(c, "text-ink")} listenClassName="text-azul" />;
    case "nao":
      return <svg viewBox="0 0 10 10" fill="none" stroke="currentColor" strokeWidth={1.3} aria-hidden className={cx(c, solto && "text-ink-2")}><circle cx="5" cy="5" r="4.2" /><path d="M2.4 7.6l5.2-5.2" /></svg>;
    case "gravando":
      return <svg viewBox="0 0 10 10" fill="none" stroke="currentColor" strokeWidth={1.4} aria-hidden className={cx(c, solto && "text-azul")}><circle cx="5" cy="5" r="4.2" /><circle cx="5" cy="5" r="2.2" fill="currentColor" stroke="none" /></svg>;
    case "pronta":
      return <CheckIcon strokeWidth={3} className={cx(c, "scale-125 text-ok")} />;
    case "zoom":
      return <InfoIcon strokeWidth={2.4} className={cx(c, "scale-110", solto && "text-ink-2")} />;
    case "espera":
    case "processando":
      return <ClockIcon strokeWidth={2.4} className={cx(c, solto && (tipo === "espera" ? "text-warn" : "text-azul-2"))} />;
    case "vaga":
    case "erro":
      return <AlertIcon strokeWidth={2.4} className={cx(c, "scale-125", solto && (tipo === "vaga" ? "text-warn" : "text-err"))} />;
  }
}

const LEGENDA: Tipo[] = ["entra", "nao", "zoom", "gravando", "pronta", "erro"];

export function Legenda({ className }: { className?: string }) {
  return (
    <ul aria-label="Legenda" className={cx("flex flex-wrap items-center gap-x-3 gap-y-1 text-[12px] text-ink-2", className)}>
      {LEGENDA.map((t) => <li key={t} className="flex items-center gap-1.5"><Sinal tipo={t} solto /> {TIPOS[t].rotulo}</li>)}
    </ul>
  );
}

export const REGRAS: { id: AutoJoinRule; label: string; curta: string; hint: string }[] = [
  { id: "TODAS", label: "Em todas as reuniões com link", curta: "em todas com link", hint: "Meet e Teams da sua agenda, organizadas por você ou não." },
  { id: "ORGANIZO", label: "Só nas que eu organizo", curta: "só nas que eu organizo", hint: "Reuniões em que você é a pessoa organizadora." },
  { id: "EXTERNOS", label: "Só com convidados de fora da empresa", curta: "só com convidados de fora", hint: "Clientes, fornecedores e candidatos; reuniões internas ficam de fora." },
  { id: "NENHUMA", label: "Em nenhuma (eu mando o robô na hora)", curta: "em nenhuma", hint: "O robô só entra onde você ligar “Ouvira entra” ou colar o link." },
];

const TONS = { ok: ["bg-ok-soft", "text-ok"], warn: ["bg-warn-soft", "text-warn"], error: ["bg-err-soft", "text-err"], info: ["bg-azul-soft", "text-azul-2"] } as const;

/** Aviso acima do calendário: ícone na cor do estado, texto em navy e, se houver, uma ação. */
export function Aviso({ tom, acao, children, className }: { tom: keyof typeof TONS; acao?: ReactNode; children: ReactNode; className?: string }) {
  const [fundo, cor] = TONS[tom];
  const Icone = tom === "ok" ? CheckIcon : tom === "info" ? InfoIcon : AlertIcon;
  return (
    <div role={tom === "error" ? "alert" : "status"} className={cx("flex flex-wrap items-center gap-x-3 gap-y-2 rounded-lg px-4 py-3 text-[13px] leading-[1.5]", fundo, className)}>
      <Icone className={cx("size-4 shrink-0", cor)} />
      <p className="min-w-0 flex-1">{children}</p>
      {acao}
    </div>
  );
}

/** Botões com 44 px no celular. */
export const TOQUE = "max-md:h-11";
/** Link de texto que também tem área de toque de 44 px no celular. */
export const LINK = "inline-flex items-center rounded text-[12px] font-semibold text-azul-2 hover:underline disabled:opacity-50 max-md:min-h-11 max-md:text-[13px]";
/** Envolve o interruptor (20 px) com uma área de toque de 44 px. */
export const TOQUE_CHAVE = "flex items-center gap-2 [&>button]:after:absolute [&>button]:after:-inset-x-1 [&>button]:after:-inset-y-3 [&>button]:after:content-['']";
