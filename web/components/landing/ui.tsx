import type { ReactNode } from "react";
import { cx } from "../ui/primitives";

/** Etiqueta de seção em pílula com contorno (direção D). */
export function Tag({ children, className, dark }: { children: ReactNode; className?: string; dark?: boolean }) {
  return (
    <p className={cx("inline-flex h-8 items-center rounded-full border-[1.2px] px-4 text-[13px] font-semibold lg:text-[14px]", dark ? "border-white text-white" : "border-ld-navy text-ld-navy", className)}>
      {children}
    </p>
  );
}

/** Título de seção em Bricolage 800. */
export function H2({ id, children, className }: { id: string; children: ReactNode; className?: string }) {
  return (
    <h2 id={id} className={cx("text-balance font-display text-[32px] font-extrabold leading-[1.05] tracking-[-0.035em] text-ld-navy sm:text-[48px] lg:text-[64px] lg:leading-[1.02] lg:tracking-[-0.04em]", className)}>
      {children}
    </h2>
  );
}

/** Ícones da faixa de fatos e das etapas (traço 2,4 px, caixa 48). */
export function FactIcon({ name, className }: { name: string; className?: string }) {
  return (
    <span aria-hidden className={cx("grid size-12 place-items-center rounded-[15px] bg-ld-azul-soft text-ld-azul", className)}>
      <svg viewBox="0 0 48 48" fill="none" stroke="currentColor" strokeWidth={2.4} strokeLinecap="round" strokeLinejoin="round" className="size-full">
        {name === "lingua" && (
          <>
            <rect x="10" y="13" width="28" height="20" rx="7" />
            <path d="M18 33l-3 6 9-6" />
            <text x="24" y="28" textAnchor="middle" fontSize="12" fontWeight="800" fill="currentColor" stroke="none" fontFamily="inherit">
              pt
            </text>
          </>
        )}
        {name === "relogio" && (
          <>
            <circle cx="24" cy="24" r="14" />
            <path d="M24 16v8l6 4" />
          </>
        )}
        {name === "apagado" && (
          <>
            {[8, 16, 22, 14, 8].map((h, k) => (
              <rect key={k} x={11 + k * 6} y={24 - h / 2} width="3" height={h} rx="1.5" fill="currentColor" stroke="none" opacity=".45" />
            ))}
            <path d="M9 37L39 11" strokeWidth={2.8} />
          </>
        )}
        {name === "arquivo" && (
          <>
            <path d="M14 10h14l7 7v21H14z" />
            <path d="M20 30V20M16 24l4-4 4 4" />
          </>
        )}
      </svg>
    </span>
  );
}
