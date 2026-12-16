"use client";

import { AnimatePresence, m } from "motion/react";
import { useEffect, useId, useRef, useState, type FormEvent } from "react";
import { esperarToken, loadTurnstile } from "@/lib/turnstile";
import { isValidEmail, joinWaitlist } from "@/lib/waitlist";
import { cx } from "./primitives";

type Status = "idle" | "loading" | "success";

const TURNSTILE_KEY = process.env.NEXT_PUBLIC_TURNSTILE_SITE_KEY;

/**
 * Formulário da lista de espera (direção D): só e-mail, valida no cliente e envia para POST /api/waitlist
 * (lib/waitlist.ts). Estados no FigCraft, página "Landing v2", quadro "Landing D · estados".
 * `onBlue`: sobre o card azul do CTA final (mensagem de erro em branco).
 * Com a chave do Turnstile no build, a verificação anti-robô (#157) carrega no primeiro foco do campo,
 * em modo "interaction-only": quase sempre invisível. O token vai junto e a API decide se exige.
 */
export function WaitlistForm({ inputId, onBlue = false, className }: { inputId: string; onBlue?: boolean; className?: string }) {
  const [email, setEmail] = useState("");
  const [status, setStatus] = useState<Status>("idle");
  const [error, setError] = useState("");
  const errId = useId();
  const loading = status === "loading";
  const tsSlot = useRef<HTMLDivElement>(null);
  const tsId = useRef<string | null>(null);
  const tsToken = useRef("");
  const [tsWanted, setTsWanted] = useState(false);

  useEffect(() => {
    if (!TURNSTILE_KEY || !tsWanted) return;
    let alive = true;
    loadTurnstile().then(
      (t) => {
        if (!alive || !tsSlot.current || tsId.current) return;
        tsId.current = t.render(tsSlot.current, {
          sitekey: TURNSTILE_KEY,
          language: "pt-br",
          appearance: "interaction-only",
          action: "waitlist",
          callback: (tk: string) => (tsToken.current = tk),
          "expired-callback": () => (tsToken.current = ""),
          "error-callback": () => (tsToken.current = ""),
        });
      },
      () => {},
    );
    return () => {
      alive = false;
      const t = (window as unknown as { turnstile?: { remove?: (id?: string) => void } }).turnstile;
      if (tsId.current) t?.remove?.(tsId.current);
      tsId.current = null;
      tsToken.current = "";
    };
  }, [tsWanted]);

  function resetTurnstile() {
    tsToken.current = "";
    if (tsId.current) (window as unknown as { turnstile?: { reset: (id?: string) => void } }).turnstile?.reset(tsId.current);
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (loading) return;
    if (!isValidEmail(email)) {
      setError("Digite um e-mail válido, como nome@empresa.com.");
      return;
    }
    setError("");
    setStatus("loading");
    const token = TURNSTILE_KEY && tsId.current ? await esperarToken(() => tsToken.current) : "";
    const res = await joinWaitlist(email, token || undefined);
    if (res.ok) setStatus("success");
    else {
      setStatus("idle");
      setError(res.message);
      resetTurnstile();
    }
  }

  return (
    <div className={cx("relative w-full", className)}>
      <AnimatePresence mode="wait" initial={false}>
        {status === "success" ? (
          <m.div
            key="ok"
            role="status"
            initial={{ opacity: 0, scale: 0.96, y: 8 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            transition={{ duration: 0.5, ease: [0.22, 1, 0.36, 1] }}
            className="ld-shadow-3 flex min-h-16 items-center gap-3 rounded-full border border-azul-line bg-white px-4 py-2"
          >
            <span className="grid size-[34px] shrink-0 place-items-center rounded-full bg-ok text-white">
              <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
                <m.path d="M5 12.5l4.5 4.5L19 7.5" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.5, delay: 0.2, ease: "easeOut" }} />
              </svg>
            </span>
            <span className="text-left text-[15px] font-bold leading-tight text-navy sm:text-[16px]">Vaga garantida! Confirme o e-mail para ganhar seu link de indicação.</span>
          </m.div>
        ) : (
          <m.form key="form" noValidate onSubmit={onSubmit} aria-busy={loading} exit={{ opacity: 0, y: -6 }} transition={{ duration: 0.2 }} className="flex flex-col gap-2.5 sm:block">
            <div className="relative">
              <label htmlFor={inputId} className="sr-only">
                Seu e-mail
              </label>
              <input
                id={inputId}
                type="email"
                name="email"
                inputMode="email"
                autoComplete="email"
                placeholder="seu@email.com"
                value={email}
                onFocus={() => setTsWanted(true)}
                onChange={(e) => {
                  setTsWanted(true);
                  setEmail(e.target.value);
                  if (error) setError("");
                }}
                aria-invalid={error ? true : undefined}
                aria-describedby={error ? errId : undefined}
                disabled={loading}
                className={cx(
                  "ld-shadow-3 h-[52px] w-full rounded-full border-[1.5px] bg-white px-6 text-[16px] text-navy outline-none transition-[border-color,box-shadow] duration-200 placeholder:text-placeholder disabled:opacity-80 sm:h-16 sm:pl-7 sm:pr-[210px]",
                  error ? "border-err" : "border-transparent focus:border-azul",
                  "focus-visible:!outline-none focus-visible:ring-4 focus-visible:ring-azul/25",
                )}
              />
              <Submit loading={loading} className="hidden sm:absolute sm:right-2 sm:top-2 sm:flex sm:h-12 sm:w-[190px]" />
            </div>
            <Submit loading={loading} className="flex h-[52px] w-full sm:hidden" />
            {TURNSTILE_KEY ? <div ref={tsSlot} className="flex justify-center empty:hidden" /> : null}
            <p
              id={errId}
              role="alert"
              className={cx("px-6 text-left text-[14px]", onBlue ? "font-semibold text-white" : "font-medium text-err", error ? "mt-1 sm:mt-2.5" : "sr-only")}
            >
              {error}
            </p>
          </m.form>
        )}
      </AnimatePresence>
    </div>
  );
}

function Submit({ loading, className }: { loading: boolean; className?: string }) {
  return (
    <button
      type="submit"
      disabled={loading}
      className={cx(
        "ld-btn items-center justify-center gap-2 rounded-full bg-navy text-[16px] font-semibold text-white hover:bg-navy-2 active:bg-navy-3 disabled:cursor-progress disabled:opacity-75",
        className,
      )}
    >
      {loading ? (
        <>
          <span aria-hidden className="ld-spin size-[18px] rounded-full border-[2.4px] border-white/35 border-t-white" />
          <span className="sr-only">Enviando</span>
        </>
      ) : (
        <>
          Entrar na lista
          <svg viewBox="0 0 24 24" className="size-[18px]" fill="none" stroke="currentColor" strokeWidth={2.4} strokeLinecap="round" strokeLinejoin="round" aria-hidden>
            <path d="M5 12h14M13 6l6 6-6 6" />
          </svg>
        </>
      )}
    </button>
  );
}
