"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { BrandMark, Spinner, buttonClass } from "@/components/app/ui";
import { confirmWaitlist, type WaitlistConfirmResult } from "@/lib/waitlist";

type State = "loading" | WaitlistConfirmResult;

const COPY: Record<Exclude<State, "loading">, { title: string; text: string }> = {
  confirmed: {
    title: "Sua vaga está confirmada",
    text: "Você está na lista de espera da Ouvira. Quando abrirmos novas vagas no beta, o convite chega neste mesmo e-mail.",
  },
  invalid: {
    title: "Este link não vale mais",
    text: "O link de confirmação está incompleto ou já expirou. Entre na lista de novo com o seu e-mail e mandamos um link novo.",
  },
  error: {
    title: "Não deu para confirmar agora",
    text: "Não conseguimos falar com o servidor. Confira sua internet e tente de novo em instantes.",
  },
};

/** Lê o token da URL, confirma na API e mostra o resultado (confirmada, link inválido ou erro de conexão). */
export function WaitlistConfirmView() {
  const [state, setState] = useState<State>("loading");
  const [attempt, setAttempt] = useState(0);
  const started = useRef(-1);

  useEffect(() => {
    if (started.current === attempt) return; // o StrictMode roda o efeito duas vezes no dev
    started.current = attempt;
    const token = new URLSearchParams(window.location.search).get("token") ?? "";
    let alive = true;
    confirmWaitlist(token).then((result) => {
      if (alive) setState(result);
    });
    return () => {
      alive = false;
    };
  }, [attempt]);

  return (
    <main className="grid min-h-dvh place-items-center bg-bg px-5 py-16">
      <div className="mx-auto flex w-full max-w-[480px] flex-col items-center rounded-card border border-line bg-white px-6 py-10 text-center shadow-soft sm:px-10">
        <BrandMark size={128} />
        {state === "loading" ? (
          <div role="status" className="mt-6 flex items-center gap-2 text-[15px] text-ink-2">
            <Spinner className="text-azul" />
            Confirmando sua vaga...
          </div>
        ) : (
          <div aria-live="polite">
            {state === "confirmed" && (
              <span className="mt-6 inline-flex items-center rounded-full bg-ok-soft px-3 py-1 text-[12px] font-semibold text-ok">E-mail confirmado</span>
            )}
            <h1 className="font-display mt-4 text-[28px] font-extrabold leading-[1.15] tracking-[-0.035em] text-ink">{COPY[state].title}</h1>
            <p className="mt-3 text-[15px] leading-[1.55] text-ink-2">{COPY[state].text}</p>
            <div className="mt-7 flex flex-wrap justify-center gap-3">
              {state === "error" ? (
                <button
                  type="button"
                  className={buttonClass("primary", "lg")}
                  onClick={() => {
                    setState("loading");
                    setAttempt((n) => n + 1);
                  }}
                >
                  Tentar de novo
                </button>
              ) : state === "invalid" ? (
                <Link href="/#lista" className={buttonClass("primary", "lg")}>Entrar na lista de novo</Link>
              ) : null}
              <Link href="/" className={buttonClass(state === "confirmed" ? "primary" : "secondary", "lg")}>Conhecer a Ouvira</Link>
            </div>
          </div>
        )}
      </div>
    </main>
  );
}
