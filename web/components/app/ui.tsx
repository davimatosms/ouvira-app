"use client";

import { Logo } from "@/components/ui/Logo";
import { AnimatePresence, m } from "motion/react";
import { useEffect, useId, useRef } from "react";
import type { ButtonHTMLAttributes, ReactNode } from "react";
import { cx } from "@/components/ui/primitives";
import { EASE_SOFT } from "@/lib/tokens";
import { buttonClass } from "./buttonClass";
import type { Status } from "@/lib/types";
import { AlertIcon, CheckIcon, ClockIcon, CloseIcon } from "./icons";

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
  return <div aria-hidden className={cx("animate-pulse rounded-2xl bg-sand", className)} />;
}

/** Símbolo da marca (Fala e escuta): fala em navy, escuta em azul. */
export function BrandMark({ size = 160, className, pulse }: { size?: number; className?: string; pulse?: boolean }) {
  const px = Math.round(Math.min(size * 0.5, 96));
  return <Logo className={cx("mx-auto select-none text-ink", pulse && "logo-pulse", className)} listenClassName="text-azul" style={{ width: px, height: px }} />;
}

const STATUS: Record<Status, { label: string; cls: string }> = {
  DONE: { label: "Pronta", cls: "bg-ok-soft text-ok" },
  PROCESSING: { label: "Processando", cls: "bg-warn-soft text-warn" },
  QUEUED: { label: "Na fila", cls: "bg-neutral-soft text-ink-2" },
  FAILED: { label: "Falhou", cls: "bg-err-soft text-err" },
};

/** Selo de status (28 px) com ícone, igual ao componente "status" do design. */
export function StatusBadge({ status, className }: { status: Status; className?: string }) {
  const { label, cls } = STATUS[status];
  return (
    <span className={cx("inline-flex h-7 shrink-0 items-center gap-1.5 whitespace-nowrap rounded-full pl-2.5 pr-3 text-[13px] font-semibold", cls, className)}>
      {status === "PROCESSING" ? (
        <span aria-hidden className="inline-block size-3 animate-spin rounded-full border-2 border-current border-r-transparent motion-reduce:animate-none" />
      ) : status === "QUEUED" ? (
        <ClockIcon className="size-3.5" />
      ) : status === "FAILED" ? (
        <AlertIcon className="size-3.5" />
      ) : (
        <CheckIcon className="size-3.5" />
      )}
      {label}
    </span>
  );
}

export function ProgressBar({ value, className }: { value: number; className?: string }) {
  return (
    <div role="progressbar" aria-valuenow={Math.round(value * 100)} aria-valuemin={0} aria-valuemax={100} className={cx("h-2 overflow-hidden rounded-full bg-sand", className)}>
      <div className="h-full rounded-full bg-azul transition-[width] duration-700 ease-out" style={{ width: `${Math.round(Math.min(1, Math.max(0, value)) * 100)}%` }} />
    </div>
  );
}

export function Switch({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <button type="button" role="switch" aria-checked={checked} aria-label={label} onClick={() => onChange(!checked)} className={cx("relative h-7 w-12 shrink-0 rounded-full transition-colors duration-300", checked ? "bg-azul" : "bg-track")}>
      <span className={cx("absolute top-0.5 size-6 rounded-full bg-white shadow transition-[left] duration-300", checked ? "left-[22px]" : "left-0.5")} />
    </button>
  );
}

export function Chips<T extends string>({ items, value, onChange, label }: { items: { id: T; label: string }[]; value: T; onChange: (v: T) => void; label: string }) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap gap-2">
      {items.map((it) => (
        <button key={it.id} type="button" aria-pressed={value === it.id} onClick={() => onChange(it.id)} className={cx("h-9 rounded-full border px-4 text-[14px] font-semibold transition-colors", value === it.id ? "border-azul bg-azul text-white" : "border-line bg-white text-ink-2 hover:bg-sand")}>
          {it.label}
        </button>
      ))}
    </div>
  );
}

/** Modal acessível: Esc fecha, foco entra e volta, clique fora fecha. */
export function Modal({ open, onClose, title, children, width = 560, closable = true }: { open: boolean; onClose: () => void; title: string; children: ReactNode; width?: number; closable?: boolean }) {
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
        const f = [...node.querySelectorAll<HTMLElement>('a[href],button:not([disabled]),input:not([disabled]),textarea,select,[tabindex="0"]')];
        if (!f.length) return;
        const first = f[0];
        const last = f[f.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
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

  return (
    <AnimatePresence>
      {open && (
        <m.div className="fixed inset-0 z-[80] flex items-end justify-center bg-ink/45 p-0 sm:items-center sm:p-5" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.25 }} onMouseDown={(e) => e.target === e.currentTarget && closable && onClose()}>
          <m.div
            ref={ref}
            role="dialog"
            aria-modal="true"
            aria-labelledby={id}
            tabIndex={-1}
            className="max-h-[92dvh] w-full overflow-y-auto rounded-t-[28px] bg-white p-6 shadow-card outline-none sm:rounded-[28px] sm:p-8"
            style={{ maxWidth: width }}
            initial={{ opacity: 0, y: 24, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 16 }}
            transition={{ duration: 0.35, ease: EASE_SOFT }}
          >
            <div className="mb-5 flex items-start justify-between gap-4">
              <h2 id={id} className="font-display text-[22px] font-extrabold tracking-[-0.035em]">
                {title}
              </h2>
              {closable && (
                <button type="button" onClick={onClose} aria-label="Fechar" className="grid size-9 shrink-0 place-items-center rounded-full text-mute hover:bg-sand">
                  <CloseIcon className="size-5" />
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
  const t = { warn: "border-[#F3D9A4] bg-[#FEF6E4] text-[#78350F]", error: "border-err-line bg-[#FEF2F2] text-err-dark", ok: "border-[#BBF7D0] bg-ok-soft text-[#166534]", info: "border-line bg-sand text-ink-2" }[tone];
  return (
    <div role={tone === "error" ? "alert" : "status"} className={cx("rounded-2xl border px-4 py-3 text-[14px] leading-[1.5]", t, className)}>
      {children}
    </div>
  );
}

/** Selo de função que ainda não chegou à API. */
export function SoonBadge({ className }: { className?: string }) {
  return <span className={cx("inline-flex items-center whitespace-nowrap rounded-full border border-azul-line bg-azul-soft px-2 py-0.5 text-[11px] font-bold leading-none text-azul-2", className)}>Em breve</span>;
}

export function EmptyState({ marca = true, title, text, children }: { marca?: boolean; title: string; text: string; children?: ReactNode }) {
  return (
    <div className="mx-auto flex max-w-[460px] flex-col items-center px-4 py-12 text-center">
      {marca && <BrandMark size={190} />}
      <h2 className="font-display mt-5 text-[24px] font-extrabold tracking-[-0.035em]">{title}</h2>
      <p className="mt-2 text-[15px] leading-[1.55] text-ink-2">{text}</p>
      {children && <div className="mt-6 flex flex-col items-center gap-3">{children}</div>}
    </div>
  );
}

export function PageHeader({ title, sub, action }: { title: string; sub?: string; action?: ReactNode }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 className="font-display text-[28px] font-extrabold tracking-[-0.035em] sm:text-[32px]">{title}</h1>
        {sub && <p className="mt-1.5 max-w-[620px] text-[15px] leading-[1.5] text-ink-2">{sub}</p>}
      </div>
      {action}
    </div>
  );
}

export const inputClass = "h-12 w-full rounded-2xl border border-line bg-white px-4 text-[16px] text-ink placeholder:text-dot transition-colors focus:border-azul focus:outline-none focus:ring-4 focus:ring-azul-soft";
