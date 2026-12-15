"use client";

import { AnimatePresence, m } from "motion/react";
import { useEffect, useRef, useState } from "react";
import { Logo } from "../ui/Logo";
import { CloseIcon, MenuIcon } from "../ui/icons";
import { NAV_LINKS } from "./data";

export function focusWaitlist() {
  window.setTimeout(() => document.getElementById("email-hero")?.focus({ preventScroll: true }), 900);
}

function Arrow({ className = "size-4" }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2.4} strokeLinecap="round" strokeLinejoin="round" className={className} aria-hidden>
      <path d="M7 17L17 7M9 7h8v8" />
    </svg>
  );
}

/** Topo da direção D: selo da lista, menu em pílula no centro e CTA. `base="/"` nas páginas internas. */
export function Nav({ base = "" }: { base?: string }) {
  const [open, setOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const toggle = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      setOpen(false);
      toggle.current?.focus();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open]);

  return (
    <header data-scrolled={scrolled || open} className="fixed inset-x-0 top-0 z-50 px-4 pt-4 lg:px-8 lg:pt-6">
      <div className="mx-auto flex max-w-[1344px] items-center justify-between gap-4">
        <a
          href={`${base}#lista`}
          onClick={focusWaitlist}
          className="ld-btn ld-chip flex h-10 items-center gap-2.5 rounded-full bg-white pl-4 pr-5 text-[13px] font-semibold lg:h-[46px] lg:text-[14.5px]"
        >
          <span aria-hidden className="relative grid size-5 place-items-center">
            <i className="pulse-dot size-[11px] rounded-full bg-[#16A34A]" />
          </span>
          Lista de espera aberta
        </a>

        <nav aria-label="Principal" className="ld-pill absolute left-1/2 hidden h-[58px] -translate-x-1/2 items-center gap-1 rounded-full pl-2 pr-4 lg:flex">
          <a href={`${base}#topo`} aria-label="Ouvira, início" className="ld-btn mr-3 grid size-[42px] place-items-center rounded-full bg-navy">
            <Logo className="size-6 text-white" listenClassName="text-azul-claro" />
          </a>
          <ul className="flex items-center gap-7">
            {NAV_LINKS.map((l) => (
              <li key={l.href}>
                <a href={`${base}${l.href}`} className="ld-link rounded-md text-[15.5px] font-medium text-navy">
                  {l.label}
                </a>
              </li>
            ))}
          </ul>
        </nav>

        <a
          href={`${base}#lista`}
          onClick={focusWaitlist}
          className="ld-btn hidden h-[46px] items-center gap-1.5 rounded-full bg-navy px-6 text-[15px] font-semibold text-white hover:bg-navy-2 active:bg-navy-3 lg:inline-flex"
        >
          Entrar na lista <Arrow />
        </a>

        <button
          ref={toggle}
          type="button"
          className="ld-btn ld-chip grid size-11 place-items-center rounded-full bg-white text-navy hover:bg-soft lg:hidden"
          aria-expanded={open}
          aria-controls="menu-celular"
          aria-label={open ? "Fechar menu" : "Abrir menu"}
          onClick={() => setOpen((v) => !v)}
        >
          {open ? <CloseIcon className="size-5" /> : <MenuIcon className="size-5" />}
        </button>
      </div>

      <AnimatePresence>
        {open && (
          <m.div
            id="menu-celular"
            initial={{ opacity: 0, y: -12, scale: 0.97 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -8, scale: 0.98 }}
            transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            style={{ transformOrigin: "top right" }}
            className="ld-shadow-2 mx-auto mt-3 max-w-[480px] rounded-[26px] bg-white p-3 lg:hidden"
          >
            <ul>
              {NAV_LINKS.map((l) => (
                <li key={l.href}>
                  <a href={`${base}${l.href}`} onClick={() => setOpen(false)} className="flex h-12 items-center rounded-2xl px-4 text-[17px] font-semibold transition-colors hover:bg-soft active:bg-ceu-2">
                    {l.label}
                  </a>
                </li>
              ))}
            </ul>
            <a
              href={`${base}#lista`}
              onClick={() => {
                setOpen(false);
                focusWaitlist();
              }}
              className="ld-btn mt-2 flex h-[52px] items-center justify-center gap-2 rounded-full bg-navy text-[16px] font-semibold text-white hover:bg-navy-2 active:bg-navy-3"
            >
              Entrar na lista <Arrow />
            </a>
          </m.div>
        )}
      </AnimatePresence>
    </header>
  );
}
