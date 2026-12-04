import { cx } from "../ui/primitives";

/** Etiqueta "Em breve" dos recursos que ainda não estão no ar. */
export function SoonBadge({ className }: { className?: string }) {
  return <span className={cx("inline-flex h-[26px] shrink-0 items-center rounded-full bg-azul-soft px-3 text-[12px] font-bold text-azul-2", className)}>Em breve</span>;
}

/** Ícones dos recursos novos (traço 2,4 px, caixa 48). */
export function FeatIcon({ name, className }: { name: string; className?: string }) {
  return (
    <span aria-hidden className={cx("grid size-12 place-items-center rounded-[15px] bg-azul-soft text-azul", className)}>
      <svg viewBox="0 0 48 48" fill="none" stroke="currentColor" strokeWidth={2.4} strokeLinecap="round" strokeLinejoin="round" className="size-full">
        {name === "ask" && (
          <>
            <rect x="9" y="12" width="30" height="20" rx="7" />
            <path d="M17 32l-2 6 8-6" />
            <path d="M18 22h12M18 27h7" />
          </>
        )}
        {name === "mail" && (
          <>
            <rect x="9" y="14" width="30" height="21" rx="5" />
            <path d="M11 18l13 9 13-9" />
          </>
        )}
        {name === "semana" && (
          <>
            <rect x="10" y="13" width="28" height="25" rx="5" />
            <path d="M10 21h28M17 9v7M31 9v7" />
            <path d="M17 28h4M26 28h5M17 33h8" />
          </>
        )}
        {name === "fala" && <path d="M13 36V26M21 36V16M29 36V22M37 36V12" strokeWidth={3.6} />}
        {name === "coach" && (
          <>
            <rect x="18" y="9" width="12" height="20" rx="6" />
            <path d="M12 24a12 12 0 0 0 24 0M24 36v4" />
          </>
        )}
        {name === "enviar" && <path d="M12 36L36 12M36 12H20M36 12v16" />}
        {name === "pasta" && <path d="M9 17a3 3 0 0 1 3-3h8l4 4h12a3 3 0 0 1 3 3v14a3 3 0 0 1-3 3H12a3 3 0 0 1-3-3z" />}
      </svg>
    </span>
  );
}
