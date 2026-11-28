import type { CSSProperties, ReactNode } from "react";
import { SPEAKERS } from "@/lib/tokens";
import { CheckIcon } from "./icons";

export function cx(...c: (string | false | null | undefined)[]) {
  return c.filter(Boolean).join(" ");
}

/** Avatar redondo com a inicial do falante. */
export function Avatar({ letter, speaker, size = 28, className }: { letter: string; speaker: number; size?: number; className?: string }) {
  return (
    <span
      aria-hidden
      className={cx("inline-grid shrink-0 place-items-center rounded-full font-bold text-white", className)}
      style={{ width: size, height: size, background: SPEAKERS[speaker], fontSize: size * 0.46 }}
    >
      {letter}
    </span>
  );
}

/** Pílula pequena (chips de plataforma, prazo, etiquetas). */
export function Chip({ children, className = "", style }: { children: ReactNode; className?: string; style?: CSSProperties }) {
  // Cores padrão só entram quando quem usa não define as suas (evita briga de utilitários).
  const bg = /(^|\s)bg-/.test(className) ? "" : "bg-white";
  const border = /(^|\s)border-(ink|line|sand|terra|\[#|ok)/.test(className) ? "" : "border-line";
  const color = /(^|\s)text-(ink|white|ok|terra|mute)/.test(className) ? "" : "text-ink";
  return (
    <span
      className={cx("inline-flex items-center justify-center whitespace-nowrap rounded-full border font-semibold", bg, border, color, className)}
      style={style}
    >
      {children}
    </span>
  );
}

/** Círculo verde com o ✓. */
export function OkDot({ size = 20 }: { size?: number }) {
  return (
    <span aria-hidden className="inline-grid shrink-0 place-items-center rounded-full bg-ok-soft text-ok" style={{ width: size, height: size }}>
      <CheckIcon style={{ width: size * 0.62, height: size * 0.62, strokeWidth: 3 }} />
    </span>
  );
}

export function Eyebrow({ children, className }: { children: ReactNode; className?: string }) {
  return <p className={cx("text-[13px] font-bold uppercase tracking-[0.14em] text-terra-dark", className)}>{children}</p>;
}

export function SectionTitle({ children, className, as: Tag = "h2" }: { children: ReactNode; className?: string; as?: "h1" | "h2" }) {
  return <Tag className={cx("text-balance text-[34px] font-extrabold leading-[1.12] tracking-[-0.03em] text-ink sm:text-[44px] lg:text-[50px]", className)}>{children}</Tag>;
}

/** Casca de card branco com sombra quente. */
export function CardShell({ children, className, style }: { children: ReactNode; className?: string; style?: CSSProperties }) {
  return (
    <div className={cx("rounded-[20px] border border-line bg-white shadow-card", className)} style={style}>
      {children}
    </div>
  );
}
