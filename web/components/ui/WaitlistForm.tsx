"use client";

import { AnimatePresence, m } from "motion/react";
import { useId, useState, type FormEvent, type PointerEvent } from "react";
import { isValidEmail, joinWaitlist } from "@/lib/waitlist";
import { ArrowIcon, MailIcon } from "./icons";
import { cx } from "./primitives";

type Status = "idle" | "loading" | "success";

function glowMove(e: PointerEvent<HTMLElement>) {
  const r = e.currentTarget.getBoundingClientRect();
  e.currentTarget.style.setProperty("--mx", `${e.clientX - r.left}px`);
  e.currentTarget.style.setProperty("--my", `${e.clientY - r.top}px`);
}

/**
 * Formulário da lista de espera: só e-mail, valida no cliente e mostra um sucesso animado.
 * O envio está isolado em lib/waitlist.ts.
 */
export function WaitlistForm({ inputId, dark = false, className }: { inputId: string; dark?: boolean; className?: string }) {
  const [email, setEmail] = useState("");
  const [status, setStatus] = useState<Status>("idle");
  const [error, setError] = useState("");
  const errId = useId();

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!isValidEmail(email)) {
      setError("Digite um e-mail válido, como nome@empresa.com.");
      return;
    }
    setError("");
    setStatus("loading");
    const res = await joinWaitlist(email);
    if (res.ok) setStatus("success");
    else {
      setStatus("idle");
      setError(res.message);
    }
  }

  return (
    <div className={cx("relative w-full", className)}>
      <AnimatePresence mode="wait" initial={false}>
        {status === "success" ? (
          <m.div
            key="ok"
            role="status"
            initial={{ opacity: 0, scale: 0.94, y: 10 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            transition={{ duration: 0.6, ease: [0.22, 1, 0.36, 1] }}
            className="flex h-16 items-center justify-center gap-3 rounded-full border border-[#BBF7D0] bg-white px-6 shadow-pill"
          >
            <span className="grid size-9 shrink-0 place-items-center rounded-full bg-ok text-white">
              <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
                <m.path d="M5 12.5l4.5 4.5L19 7.5" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.5, delay: 0.25, ease: "easeOut" }} />
              </svg>
            </span>
            <span className="text-left text-[15px] font-bold leading-tight text-ink sm:text-[17px]">Pronto! Avisamos quando sua vaga abrir.</span>
          </m.div>
        ) : (
          <m.form
            key="form"
            noValidate
            onSubmit={onSubmit}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.25 }}
            className="flex flex-col gap-3 sm:block"
          >
            <div className="relative sm:h-16">
              <label htmlFor={inputId} className="sr-only">
                Seu e-mail
              </label>
              <MailIcon className="pointer-events-none absolute left-6 top-1/2 size-[22px] -translate-y-1/2 text-dot sm:left-[30px]" />
              <input
                id={inputId}
                type="email"
                name="email"
                inputMode="email"
                autoComplete="email"
                placeholder="seu@email.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                aria-invalid={error ? true : undefined}
                aria-describedby={error ? errId : undefined}
                disabled={status === "loading"}
                className={cx(
                  "h-14 w-full rounded-full border-[1.5px] bg-white pl-[58px] pr-5 text-[17px] text-ink shadow-pill outline-none transition-colors placeholder:text-mute sm:h-16 sm:pl-16 sm:pr-[220px] sm:text-[18px]",
                  error ? "border-red-600" : "border-line focus:border-terra",
                  "focus-visible:ring-4 focus-visible:ring-terra/20",
                )}
              />
              <SubmitButton dark={dark} loading={status === "loading"} className="hidden sm:flex sm:absolute sm:right-2 sm:top-2 sm:h-12 sm:w-[188px]" />
            </div>
            <SubmitButton dark={dark} loading={status === "loading"} className="flex h-14 w-full sm:hidden" />
            <p id={errId} role="alert" className={cx("px-5 text-left text-[14px] font-medium", dark ? "text-[#FFEDD5]" : "text-red-700", !error && "sr-only")}>
              {error}
            </p>
          </m.form>
        )}
      </AnimatePresence>
    </div>
  );
}

function SubmitButton({ dark, loading, className }: { dark: boolean; loading: boolean; className?: string }) {
  return (
    <button
      type="submit"
      disabled={loading}
      onPointerMove={glowMove}
      className={cx(
        "btn-glow items-center justify-center gap-2 rounded-full text-[17px] font-bold text-white disabled:opacity-70",
        dark ? "bg-ink !text-bg shadow-[0_8px_20px_rgba(0,0,0,0.25)] focus-visible:!outline-[#FED7AA]" : "bg-[linear-gradient(180deg,#CE4C15,#B53A08)] shadow-glow",
        className,
      )}
    >
      {loading ? (
        <span className="size-5 animate-spin rounded-full border-2 border-current border-t-transparent" aria-label="Enviando" />
      ) : (
        <>
          Entrar na lista
          <ArrowIcon className="size-[18px]" />
        </>
      )}
    </button>
  );
}
