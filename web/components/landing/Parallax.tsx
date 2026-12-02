"use client";

import { useEffect, useRef, type ReactNode } from "react";

/**
 * Parallax leve: cada filho com data-px="40" anda até 40 px para cima nos primeiros 900 px de rolagem (propriedade CSS
 * `translate`, separada do `transform` das animações). Só enquanto o bloco está na tela; desligado com
 * prefers-reduced-motion.
 */
export function Parallax({ children, className }: { children: ReactNode; className?: string }) {
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const root = ref.current;
    if (!root || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const items = Array.from(root.querySelectorAll<HTMLElement>("[data-px]"));
    let raf = 0;
    let visible = true;
    const io = new IntersectionObserver(([e]) => (visible = e.isIntersecting));
    io.observe(root);
    const update = () => {
      raf = 0;
      if (!visible) return;
      const p = Math.min(1, window.scrollY / 900);
      for (const el of items) el.style.translate = `0 ${(-Number(el.dataset.px) * p).toFixed(1)}px`;
    };
    const onScroll = () => {
      if (!raf) raf = requestAnimationFrame(update);
    };
    update();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => {
      window.removeEventListener("scroll", onScroll);
      cancelAnimationFrame(raf);
      io.disconnect();
    };
  }, []);

  return (
    <div ref={ref} className={className}>
      {children}
    </div>
  );
}
