"use client";

import { AnimatePresence, m } from "motion/react";
import { useEffect, useState } from "react";
import { ArrowIcon, CloseIcon, MenuIcon } from "../ui/icons";
import { cx } from "../ui/primitives";

const LINKS = [
  { href: "#como-funciona", label: "Como funciona" },
  { href: "#recursos", label: "Recursos" },
  { href: "#privacidade", label: "Privacidade" },
  { href: "#duvidas", label: "Dúvidas" },
];

export function focusWaitlist() {
  window.setTimeout(() => document.getElementById("email-hero")?.focus({ preventScroll: true }), 900);
}

/** `base="/"` nas páginas internas, para os âncoras apontarem para a home. */
export function Navbar({ base = "" }: { base?: string }) {
  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open]);

  return (
    <header className="fixed inset-x-3 top-3.5 z-50 mx-auto max-w-[1040px] lg:top-7">
      <nav aria-label="Principal" className="relative flex h-[60px] items-center justify-between rounded-full border border-line bg-white/90 pl-3 pr-2 shadow-pill backdrop-blur-md lg:h-[66px] lg:pl-[22px] lg:pr-[10px]">
        <a href={`${base}#topo`} className="flex items-center gap-2.5 rounded-full" aria-label="Ouvira, início">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/icon-96.webp" alt="" width={42} height={42} className="size-10 lg:size-[42px]" />
          <span className="text-[22px] font-extrabold tracking-[-0.03em]">Ouvira</span>
        </a>

        <ul className="hidden items-center gap-9 lg:flex">
          {LINKS.map((l) => (
            <li key={l.href}>
              <a href={`${base}${l.href}`} className="rounded-md text-[15px] font-medium text-ink-2 transition-colors duration-300 hover:text-terra">
                {l.label}
              </a>
            </li>
          ))}
        </ul>

        <a
          href={`${base}#lista`}
          onClick={focusWaitlist}
          className="btn-glow hidden h-[42px] items-center rounded-full bg-[linear-gradient(180deg,#CE4C15,#B53A08)] px-[34px] text-[15px] font-bold text-white lg:inline-flex"
          onPointerMove={(e) => {
            const r = e.currentTarget.getBoundingClientRect();
            e.currentTarget.style.setProperty("--mx", `${e.clientX - r.left}px`);
            e.currentTarget.style.setProperty("--my", `${e.clientY - r.top}px`);
          }}
        >
          Entrar na lista
        </a>

        <button
          type="button"
          className="grid size-11 place-items-center rounded-full bg-sand text-ink transition-colors hover:bg-terra-soft lg:hidden"
          aria-expanded={open}
          aria-controls="menu-mobile"
          aria-label={open ? "Fechar menu" : "Abrir menu"}
          onClick={() => setOpen((v) => !v)}
        >
          {open ? <CloseIcon className="size-5" /> : <MenuIcon className="size-5" />}
        </button>
      </nav>

      <AnimatePresence>
        {open && (
          <m.div
            id="menu-mobile"
            initial={{ opacity: 0, y: -12, scale: 0.97 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -8, scale: 0.98 }}
            transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            style={{ transformOrigin: "top center" }}
            className="mt-2 rounded-[28px] border border-line bg-white p-3 shadow-card lg:hidden"
          >
            <ul>
              {LINKS.map((l, i) => (
                <m.li key={l.href} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 * i + 0.08, duration: 0.4, ease: [0.22, 1, 0.36, 1] }}>
                  <a href={`${base}${l.href}`} onClick={() => setOpen(false)} className="flex h-12 items-center rounded-2xl px-4 text-[17px] font-semibold text-ink hover:bg-sand">
                    {l.label}
                  </a>
                </m.li>
              ))}
            </ul>
            <a
              href={`${base}#lista`}
              onClick={() => {
                setOpen(false);
                focusWaitlist();
              }}
              className={cx("btn-glow mt-2 flex h-12 items-center justify-center gap-2 rounded-full bg-[linear-gradient(180deg,#CE4C15,#B53A08)] text-[16px] font-bold text-white")}
            >
              Entrar na lista <ArrowIcon className="size-[18px]" />
            </a>
          </m.div>
        )}
      </AnimatePresence>
    </header>
  );
}
