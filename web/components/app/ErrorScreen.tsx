"use client";

import Link from "next/link";
import { buttonClass } from "@/components/app/buttonClass";
import { BrandMark } from "@/components/app/ui";

/**
 * Tela de erro inesperado (app/error.tsx e app/global-error.tsx), no estilo da página 404.
 * Não mostra stack nem mensagem técnica: só o que a pessoa pode fazer.
 */
export function ErrorScreen({ reset }: { reset: () => void }) {
  return (
    <main className="grid min-h-dvh place-items-center bg-bg px-5 py-16">
      <div role="alert" className="mx-auto flex max-w-[460px] flex-col items-center text-center">
        <BrandMark size={200} />
        <h1 className="font-display mt-6 text-[28px] font-extrabold tracking-[-0.035em] text-ink">Algo deu errado</h1>
        <p className="mt-2 text-[15px] leading-[1.55] text-ink-2">
          Esta página teve um problema inesperado. Suas reuniões continuam salvas. Tente de novo ou volte para o início.
        </p>
        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <button type="button" onClick={() => reset()} className={buttonClass("primary", "md")}>Tentar de novo</button>
          <Link href="/" className={buttonClass("secondary", "md")}>Ir para o início</Link>
        </div>
      </div>
    </main>
  );
}
