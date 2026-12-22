"use client";

import { Logo } from "@/components/ui/Logo";
import { AnimatePresence, m } from "motion/react";
import { useEffect, useId, useRef } from "react";
import type { ButtonHTMLAttributes, CSSProperties, ReactNode } from "react";
import { cx } from "@/components/ui/primitives";
import { EASE_SOFT } from "@/lib/tokens";
import { buttonClass } from "./buttonClass";
import type { Status } from "@/lib/types";
import { AlertIcon, CheckIcon, ChevronLeftIcon, ClockIcon, CloseIcon } from "./icons";

export { buttonClass };
type Variant = "primary" | "secondary" | "ghost" | "danger" | "dangerOutline";
type Size = "sm" | "md" | "lg";

type BtnProps = ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant; size?: Size };
export function Button({ variant = "primary", size = "md", className, type = "button", ...rest }: BtnProps) {
  return <button type={type} className={buttonClass(variant, size, className)} {...rest} />;
}

export function Spinner({ className }: { className?: string }) {
  return <span aria-hidden className={cx("inline-block size-4 animate-spin rounded-full border-2 border-current border-t-transparent", className)} />;
}

export function Skeleton({ className }: { className?: string }) {
  return <div aria-hidden className={cx("animate-pulse rounded-lg bg-sand motion-reduce:animate-none", className)} />;
}

/** Larguras das linhas do esqueleto, para não parecer uma grade (título e detalhe de cada linha). */
const SKEL_W = [["w-[46%]", "w-[22%]"], ["w-[62%]", "w-[30%]"], ["w-[38%]", "w-[18%]"], ["w-[54%]", "w-[26%]"], ["w-[44%]", "w-[34%]"], ["w-[58%]", "w-[20%]"]];

/**
 * Esqueleto de lista enquanto a API não responde: linhas cinza no formato das linhas reais (sem animação
 * para quem pediu menos movimento). O leitor de tela ouve só "Carregando…". O estado vazio de verdade só
 * aparece depois da resposta.
 */
export function SkeletonRows({ rows = 5, label, aside = true, className }: { rows?: number; label: string; aside?: boolean; className?: string }) {
  return (
    <div role="status" className={className}>
      <span className="sr-only">{label}…</span>
      <ul aria-hidden className="divide-y divide-line">
        {Array.from({ length: rows }, (_, i) => {
          const [a, b] = SKEL_W[i % SKEL_W.length];
          return (
            <li key={i} className="flex min-h-12 items-center gap-4 px-4 py-3">
              <div className="min-w-0 flex-1">
                <div className={cx("h-3 animate-pulse rounded bg-sand motion-reduce:animate-none", a)} />
                <div className={cx("mt-2 h-2.5 animate-pulse rounded bg-sand motion-reduce:animate-none", b)} />
              </div>
              {aside && <div className="hidden h-[22px] w-20 shrink-0 animate-pulse rounded bg-sand motion-reduce:animate-none sm:block" />}
            </li>
          );
        })}
      </ul>
    </div>
  );
}

/** Símbolo da marca (Fala e escuta): fala em navy, escuta em azul. */
export function BrandMark({ size = 160, className, pulse }: { size?: number; className?: string; pulse?: boolean }) {
  const px = Math.round(Math.min(size * 0.5, 96));
  return <Logo className={cx("mx-auto select-none text-ink", pulse && "logo-pulse", className)} listenClassName="text-azul" style={{ width: px, height: px }} />;
}

const STATUS: Record<Status, { label: string; cls: string }> = {
  LIVE: { label: "Ao vivo", cls: "bg-azul-soft text-azul-2" },
  DONE: { label: "Pronta", cls: "bg-ok-soft text-ok" },
  PROCESSING: { label: "Transcrevendo…", cls: "bg-warn-soft text-warn" },
  QUEUED: { label: "Na fila", cls: "bg-neutral-soft text-ink-2" },
  FAILED: { label: "Falhou", cls: "bg-err-soft text-err" },
};

/** Selo de status (22 px, raio 4) com ponto de cor, igual ao "pill" do design. */
export function StatusBadge({ status, className }: { status: Status; className?: string }) {
  const { label, cls } = STATUS[status];
  return (
    <span className={cx("inline-flex h-[22px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded px-2.5 text-[12px] font-medium", cls, className)}>
      <span aria-hidden className={cx("size-1.5 rounded-full bg-current", (status === "PROCESSING" || status === "LIVE") && "animate-pulse motion-reduce:animate-none")} />
      {label}
    </span>
  );
}

/** Barra de progresso; `label` dá o nome que o leitor de tela anuncia (ex.: "Minutos usados no mês"). */
export function ProgressBar({ value, label, className }: { value: number; label: string; className?: string }) {
  return (
    <div role="progressbar" aria-label={label} aria-valuenow={Math.round(value * 100)} aria-valuemin={0} aria-valuemax={100} className={cx("h-1 overflow-hidden rounded-full bg-neutral-soft", className)}>
      <div className="h-full rounded-full bg-azul transition-[width] duration-700 ease-out" style={{ width: `${Math.round(Math.min(1, Math.max(0, value)) * 100)}%` }} />
    </div>
  );
}

export function Switch({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <button type="button" role="switch" aria-checked={checked} aria-label={label} onClick={() => onChange(!checked)} className={cx("relative h-5 w-9 shrink-0 rounded-full transition-colors duration-200", checked ? "bg-azul" : "bg-track")}>
      <span className={cx("absolute top-[3px] size-3.5 rounded-full bg-white transition-[left] duration-200", checked ? "left-[19px]" : "left-[3px]")} />
    </button>
  );
}

export function Chips<T extends string>({ items, value, onChange, label }: { items: { id: T; label: string }[]; value: T; onChange: (v: T) => void; label: string }) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap gap-2">
      {items.map((it) => (
        <button key={it.id} type="button" aria-pressed={value === it.id} onClick={() => onChange(it.id)} className={cx("h-8 rounded-md border px-3 text-[13px] transition-colors", value === it.id ? "border-azul-line bg-azul-soft font-semibold text-azul" : "border-transparent font-medium text-ink-2 hover:bg-sand")}>
          {it.label}
        </button>
      ))}
    </div>
  );
}

/**
 * Modal acessível: Esc fecha, foco entra e volta, clique fora fecha. `forma`: "janela" e "gaveta" ocupam a tela toda no
 * celular, com a seta de voltar no topo; no computador, a janela fica no centro e a gaveta, na lateral direita.
 */
export function Modal({ open, onClose, title, children, width = 560, closable = true, forma }: { open: boolean; onClose: () => void; title: string; children: ReactNode; width?: number; closable?: boolean; forma?: "janela" | "gaveta" }) {
  const id = useId();
  const ref = useRef<HTMLDivElement>(null);
  const closeRef = useRef(onClose);
  useEffect(() => {
    closeRef.current = onClose;
  });
  useEffect(() => {
    if (!open) return;
    const prev = document.activeElement as HTMLElement | null;
    const node = ref.current;
    node?.focus();
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape" && closable) closeRef.current();
      if (e.key === "Tab" && node) {
        const f = [...node.querySelectorAll<HTMLElement>('a[href],button:not([disabled]),input:not([disabled]),textarea:not([disabled]),select:not([disabled]),audio[controls],[tabindex="0"]')].filter((el) => el.getClientRects().length > 0);
        if (!f.length) {
          e.preventDefault();
          return;
        }
        const first = f[0];
        const last = f[f.length - 1];
        const at = document.activeElement;
        // Foco no próprio diálogo (logo ao abrir) ou fora dele (o elemento sumiu ao trocar de etapa): volta para dentro.
        if (!at || at === node || !node.contains(at)) {
          e.preventDefault();
          (e.shiftKey ? last : first).focus();
        } else if (e.shiftKey && at === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && at === last) {
          e.preventDefault();
          first.focus();
        }
      }
    };
    document.addEventListener("keydown", onKey);
    const overflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.removeEventListener("keydown", onKey);
      document.body.style.overflow = overflow;
      prev?.focus?.();
    };
  }, [open, closable]);

  if (forma) {
    const gaveta = forma === "gaveta";
    return (
      <AnimatePresence>
        {open && (
          <m.div className={cx("fixed inset-0 z-[80] flex bg-ink/40", gaveta ? "md:justify-end" : "md:items-center md:justify-center md:p-5")} initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.2 }} onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
            <m.div
              ref={ref}
              role="dialog"
              aria-modal="true"
              aria-labelledby={id}
              tabIndex={-1}
              className={cx("flex h-full w-full flex-col bg-white outline-none md:max-w-[var(--larg)]", !gaveta && "md:h-auto md:max-h-[92dvh] md:rounded-xl")}
              style={{ "--larg": `${width}px` } as CSSProperties}
              initial={gaveta ? { opacity: 0, x: 24 } : { opacity: 0, y: 24 }}
              animate={{ opacity: 1, x: 0, y: 0 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.25, ease: EASE_SOFT }}
            >
              <div className="flex h-[52px] shrink-0 items-center gap-1 border-b border-line px-1.5 md:h-[60px] md:justify-between md:px-6">
                <button type="button" onClick={onClose} aria-label="Voltar" className="grid size-11 shrink-0 place-items-center rounded-md text-ink-2 hover:bg-sand md:hidden">
                  <ChevronLeftIcon className="size-5" />
                </button>
                <h2 id={id} className="min-w-0 truncate text-[16px] font-semibold md:text-[17px]">{title}</h2>
                <button type="button" onClick={onClose} aria-label="Fechar" className="hidden size-8 shrink-0 place-items-center rounded-md text-ink-2 hover:bg-sand md:grid">
                  <CloseIcon className="size-5" />
                </button>
              </div>
              <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain px-4 py-5 md:px-6">{children}</div>
            </m.div>
          </m.div>
        )}
      </AnimatePresence>
    );
  }
  return (
    <AnimatePresence>
      {open && (
        <m.div className="fixed inset-0 z-[80] flex items-end justify-center bg-ink/40 p-0 sm:items-center sm:p-5" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.25 }} onMouseDown={(e) => e.target === e.currentTarget && closable && onClose()}>
          <m.div
            ref={ref}
            role="dialog"
            aria-modal="true"
            aria-labelledby={id}
            tabIndex={-1}
            className="max-h-[92dvh] w-full overflow-y-auto rounded-t-lg border border-line bg-white p-6 outline-none sm:rounded-lg"
            style={{ maxWidth: width }}
            initial={{ opacity: 0, y: 24, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 16 }}
            transition={{ duration: 0.35, ease: EASE_SOFT }}
          >
            <div className="mb-5 flex items-start justify-between gap-4">
              <h2 id={id} className="font-display text-[20px] font-extrabold tracking-[-0.02em]">
                {title}
              </h2>
              {closable && (
                <button type="button" onClick={onClose} aria-label="Fechar" className="grid size-8 shrink-0 place-items-center rounded-md text-mute hover:bg-sand">
                  <CloseIcon className="size-[18px]" />
                </button>
              )}
            </div>
            {children}
          </m.div>
        </m.div>
      )}
    </AnimatePresence>
  );
}

export function Notice({ tone = "warn", children, className }: { tone?: "warn" | "error" | "ok" | "info"; children: ReactNode; className?: string }) {
  const t = { warn: "border-warn/30 bg-warn-soft text-warn", error: "border-err-line bg-err-soft text-err-dark", ok: "border-ok/30 bg-ok-soft text-ok", info: "border-line bg-sand text-ink-2" }[tone];
  return (
    <div role={tone === "error" ? "alert" : "status"} className={cx("rounded-md border px-3.5 py-2.5 text-[13px] leading-[1.5]", t, className)}>
      {children}
    </div>
  );
}

/** Selo de função que ainda não chegou à API. */
export function SoonBadge({ className }: { className?: string }) {
  return <span className={cx("inline-flex items-center whitespace-nowrap rounded border border-azul-line bg-azul-soft px-1.5 py-0.5 text-[11px] font-semibold leading-none text-azul-2", className)}>Em breve</span>;
}

/** Estado vazio do design: cartão com o símbolo pequeno, título, texto e ações (sem ilustração). */
export function EmptyState({ marca = true, title, text, children }: { marca?: boolean; title: string; text: string; children?: ReactNode }) {
  return (
    <div className="flex flex-col items-center rounded-lg border border-line bg-white px-4 py-16 text-center">
      {marca && <BrandMark size={56} />}
      <h2 className="mt-4 text-[16px] font-semibold">{title}</h2>
      <p className="mt-1.5 max-w-[460px] text-[13px] leading-[1.55] text-ink-2">{text}</p>
      {children && <div className="mt-5 flex flex-wrap items-center justify-center gap-2">{children}</div>}
    </div>
  );
}

export function PageHeader({ title, sub, action }: { title: string; sub?: string; action?: ReactNode }) {
  return (
    <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
      <div className="flex min-w-0 flex-wrap items-baseline gap-x-3">
        <h1 className="font-display text-[22px] font-extrabold tracking-[-0.015em]">{title}</h1>
        {sub && <p className="text-[13px] text-mute">{sub}</p>}
      </div>
      {action}
    </div>
  );
}

/** Contêiner padrão do design: borda de 1 px, raio 8, sem sombra. */
export function Card({ className, children, ...rest }: { className?: string; children: ReactNode } & React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div className={cx("rounded-lg border border-line bg-white", className)} {...rest}>
      {children}
    </div>
  );
}

/** Rótulo de seção em caixa alta (11 px, 600). */
export function SectionLabel({ children, className }: { children: ReactNode; className?: string }) {
  return <p className={cx("text-[11px] font-semibold uppercase tracking-[0.08em] text-mute", className)}>{children}</p>;
}

export function Kbd({ children }: { children: ReactNode }) {
  return <kbd className="rounded border border-line bg-white px-1.5 py-0.5 font-sans text-[11px] font-medium leading-none text-mute">{children}</kbd>;
}

export const inputClass = "h-9 w-full rounded-md border border-track bg-white px-3 text-[14px] text-ink placeholder:text-placeholder transition-colors focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft";

export function Select<T extends string | number>({ value, onChange, items, label }: { value: T; onChange: (v: T) => void; items: { id: T; label: string }[]; label: string }) {
  return (
    <select value={value} onChange={(e) => onChange((typeof value === "number" ? Number(e.target.value) : e.target.value) as T)} aria-label={label} className="h-8 rounded-md border border-track bg-white px-2.5 text-[13px] text-ink-2 focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft">
      {items.map((it) => <option key={String(it.id)} value={it.id}>{it.label}</option>)}
    </select>
  );
}
