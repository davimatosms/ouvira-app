"use client";

import type { MouseEvent } from "react";

/**
 * Primeiro item da página ao navegar por Tab: pula o menu e leva o foco ao conteúdo.
 * O alvo precisa de `id` e `tabIndex={-1}`. O clique é tratado aqui (e não pelo Lenis),
 * para o foco ir de fato para o conteúdo e não só a rolagem.
 */
export function SkipLink({ target = "conteudo" }: { target?: string }) {
  function onClick(e: MouseEvent<HTMLAnchorElement>) {
    const el = document.getElementById(target);
    if (!el) return;
    e.preventDefault();
    e.stopPropagation();
    el.focus();
    el.scrollIntoView({ block: "start" });
  }
  return (
    <a
      href={`#${target}`}
      onClick={onClick}
      className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[100] focus:inline-flex focus:h-12 focus:items-center focus:rounded-full focus:bg-navy focus:px-6 focus:text-[15px] focus:font-semibold focus:text-white"
    >
      Pular para o conteúdo
    </a>
  );
}
