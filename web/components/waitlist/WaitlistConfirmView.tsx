"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { BrandMark, Spinner, buttonClass } from "@/components/app/ui";
import { confirmWaitlist, referralLink, type WaitlistConfirmResult, type WaitlistConfirmed } from "@/lib/waitlist";

type State = { state: "loading" } | WaitlistConfirmResult;

const COPY: Record<WaitlistConfirmResult["state"], { title: string; text: string }> = {
  confirmed: {
    title: "Seu link de indicação está pronto",
    text: "Sua vaga já estava garantida desde a inscrição. Agora você tem um link de indicação para subir na fila. O convite do beta chega neste mesmo e-mail.",
  },
  invalid: {
    title: "Este link não vale mais",
    text: "O link de confirmação está incompleto ou já expirou. Sua vaga na lista continua valendo. Para ganhar o link de indicação, entre na lista de novo com o seu e-mail e mandamos um link novo.",
  },
  error: {
    title: "Não deu para confirmar agora",
    text: "Não conseguimos falar com o servidor. Confira sua internet e tente de novo em instantes.",
  },
};

/** Lê o token da URL, confirma na API e mostra o resultado (confirmada, link inválido ou erro de conexão). */
export function WaitlistConfirmView() {
  const [result, setResult] = useState<State>({ state: "loading" });
  const state = result.state;
  const [attempt, setAttempt] = useState(0);
  const started = useRef(-1);

  useEffect(() => {
    if (started.current === attempt) return; // o StrictMode roda o efeito duas vezes no dev
    started.current = attempt;
    const token = new URLSearchParams(window.location.search).get("token") ?? "";
    let alive = true;
    confirmWaitlist(token).then((r) => {
      if (alive) setResult(r);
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
            {result.state === "confirmed" && result.refCode && <Referral data={result} />}
            <div className="mt-7 flex flex-wrap justify-center gap-3">
              {state === "error" ? (
                <button
                  type="button"
                  className={buttonClass("primary", "lg")}
                  onClick={() => {
                    setResult({ state: "loading" });
                    setAttempt((n) => n + 1);
                  }}
                >
                  Tentar de novo
                </button>
              ) : state === "invalid" ? (
                <Link href="/#lista" className={buttonClass("primary", "lg")}>Entrar na lista de novo</Link>
              ) : null}
              <Link href="/" className={buttonClass(state === "confirmed" && !(result.state === "confirmed" && result.refCode) ? "primary" : "secondary", "lg")}>Conhecer a Ouvira</Link>
            </div>
          </div>
        )}
      </div>
    </main>
  );
}

/** Link de indicação, indicações confirmadas e posição na fila. */
function Referral({ data }: { data: WaitlistConfirmed }) {
  const [copied, setCopied] = useState(false);
  const [fail, setFail] = useState(false);
  const link = referralLink(data.refCode);

  async function copy() {
    try {
      await navigator.clipboard.writeText(link);
      setFail(false);
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
    } catch {
      setFail(true);
    }
  }

  return (
    <section className="mt-7 rounded-card border border-line bg-bg p-5 text-left">
      {data.position !== null ? (
        <p className="text-[15px] text-ink">
          Você está na posição <strong className="font-display text-[20px] font-extrabold">{data.position}º</strong> da fila do beta.
        </p>
      ) : (
        <p className="text-[15px] text-ink">O convite do beta já foi enviado para este e-mail.</p>
      )}
      <h2 className="mt-4 text-[15px] font-semibold text-ink">Indique amigos e suba na fila</h2>
      <p className="mt-1 text-[14px] leading-[1.5] text-ink-2">Cada amigo que entrar pelo seu link e confirmar o e-mail coloca você mais perto do convite.</p>
      <div className="mt-3 flex flex-col gap-2 sm:flex-row">
        <input
          readOnly
          value={link}
          aria-label="Seu link de indicação"
          onFocus={(e) => e.currentTarget.select()}
          className="h-9 min-w-0 flex-1 rounded-[10px] border border-line bg-white px-3 text-[14px] text-ink"
        />
        <button type="button" className={buttonClass("primary", "lg")} onClick={copy}>
          {copied ? "Link copiado" : "Copiar link"}
        </button>
      </div>
      {fail && <p className="mt-2 text-[13px] text-ink-2">Seu navegador não deixou copiar. Selecione o link e copie à mão.</p>}
      <p className="mt-3 text-[13px] text-mute">
        {data.referrals === 0
          ? "Nenhuma indicação confirmada ainda."
          : `${data.referrals} ${data.referrals === 1 ? "indicação confirmada" : "indicações confirmadas"}.`}
      </p>
    </section>
  );
}
