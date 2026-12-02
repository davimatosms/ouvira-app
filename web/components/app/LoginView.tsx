"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { AppIcon, Logo } from "@/components/ui/Logo";
import { LockIcon, MailIcon } from "@/components/ui/icons";
import { ApiError, IS_DEMO, api, getToken } from "@/lib/api";
import { isValidEmail } from "@/lib/waitlist";
import { CodeInput } from "./CodeInput";
import { GoogleG } from "./icons";
import { Button, Notice, Spinner, inputClass } from "./ui";
import { DEMO_CODE } from "@/lib/demo";
import type { User } from "@/lib/types";

const GOOGLE_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID;

const TURNSTILE_KEY = process.env.NEXT_PUBLIC_TURNSTILE_SITE_KEY;

type GIS = { accounts: { id: { initialize: (c: unknown) => void; renderButton: (el: HTMLElement, o: unknown) => void } } };
type Turnstile = { render: (el: HTMLElement, o: unknown) => string; reset: (id?: string) => void };

function loadScript<T>(src: string, get: () => T | undefined): Promise<T> {
  return new Promise((resolve, reject) => {
    const ready = get();
    if (ready) return resolve(ready);
    let s = document.querySelector<HTMLScriptElement>(`script[src="${src}"]`);
    if (!s) {
      s = document.createElement("script");
      s.src = src;
      s.async = true;
      document.head.appendChild(s);
    }
    s.addEventListener("load", () => {
      const v = get();
      if (v) resolve(v);
      else reject(new Error("script"));
    });
    s.addEventListener("error", () => reject(new Error("script")));
  });
}
const loadGoogle = () => loadScript<GIS>("https://accounts.google.com/gsi/client", () => (window as unknown as { google?: GIS }).google);
const loadTurnstile = () => loadScript<Turnstile>("https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit", () => (window as unknown as { turnstile?: Turnstile }).turnstile);

export function LoginView() {
  const router = useRouter();
  const [step, setStep] = useState<"start" | "code">("start");
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState<"" | "google" | "email" | "code">("");
  const [error, setError] = useState("");
  const [codeError, setCodeError] = useState(false);
  const [wait, setWait] = useState(0);
  const googleBox = useRef<HTMLDivElement>(null);
  const tsEl = useRef<HTMLDivElement | null>(null);
  const tsId = useRef<string | undefined>(undefined);
  const tsToken = useRef("");
  const useRealGoogle = !IS_DEMO && !!GOOGLE_ID;

  useEffect(() => {
    if (getToken()) router.replace("/app/");
  }, [router]);

  // Botão oficial do Google (GIS). O `credential` vai para POST /api/auth/google.
  useEffect(() => {
    if (!useRealGoogle || step !== "start") return;
    let alive = true;
    loadGoogle().then(
      (g) => {
        if (!alive || !googleBox.current) return;
        g.accounts.id.initialize({
          client_id: GOOGLE_ID,
          callback: async (r: { credential: string }) => {
            setError("");
            setBusy("google");
            try {
              done(await api.loginGoogle(r.credential));
            } catch (e) {
              setError(e instanceof ApiError ? e.message : "Não foi possível entrar com o Google.");
              setBusy("");
            }
          },
        });
        g.accounts.id.renderButton(googleBox.current, { type: "standard", theme: "outline", size: "large", shape: "pill", text: "signin_with", locale: "pt-BR", width: Math.min(360, googleBox.current.offsetWidth || 360) });
      },
      () => alive && setError("Não foi possível carregar o login do Google. Use o e-mail."),
    );
    return () => {
      alive = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [useRealGoogle, step]);

  // Turnstile: o widget vive num elemento solto, que é encaixado no formulário a cada volta à etapa inicial.
  useEffect(() => {
    if (IS_DEMO || !TURNSTILE_KEY) return;
    const el = document.createElement("div");
    tsEl.current = el;
    let alive = true;
    loadTurnstile().then(
      (t) => {
        if (!alive) return;
        tsId.current = t.render(el, { sitekey: TURNSTILE_KEY, language: "pt-br", callback: (tk: string) => (tsToken.current = tk), "expired-callback": () => (tsToken.current = ""), "error-callback": () => (tsToken.current = "") });
      },
      () => {},
    );
    return () => {
      alive = false;
    };
  }, []);

  function mountTurnstile(slot: HTMLDivElement | null) {
    if (slot && tsEl.current && tsEl.current.parentElement !== slot) slot.appendChild(tsEl.current);
  }

  useEffect(() => {
    if (wait <= 0) return;
    const t = setTimeout(() => setWait((w) => w - 1), 1000);
    return () => clearTimeout(t);
  }, [wait]);

  function done(u: User) {
    router.replace(u.name ? "/app/" : "/app/boas-vindas/");
  }

  async function googleDemo() {
    setError("");
    setBusy("google");
    try {
      done(await api.loginGoogle("demo"));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível entrar com o Google. Tente o e-mail.");
      setBusy("");
    }
  }

  async function sendEmail(e?: React.FormEvent) {
    e?.preventDefault();
    if (!isValidEmail(email)) {
      setError("Digite um e-mail válido, como voce@empresa.com.");
      return;
    }
    if (!IS_DEMO && TURNSTILE_KEY && !tsToken.current) {
      setError("Confirme a verificação anti-robô e envie de novo.");
      setStep("start");
      return;
    }
    setError("");
    setBusy("email");
    try {
      await api.emailStart(email.trim(), tsToken.current);
      // O token do Turnstile vale uma vez só: pede outro para um eventual reenvio.
      tsToken.current = "";
      if (tsId.current) (window as unknown as { turnstile?: Turnstile }).turnstile?.reset(tsId.current);
      setStep("code");
      setCode("");
      setCodeError(false);
      setWait(60);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não deu certo. Tente de novo.");
    }
    setBusy("");
  }

  async function verify(c: string) {
    setBusy("code");
    setCodeError(false);
    setError("");
    try {
      done(await api.emailVerify(email.trim(), c));
    } catch (err) {
      setCodeError(true);
      setError(err instanceof ApiError ? err.message : "Não deu certo. Tente de novo.");
      setCode("");
      setBusy("");
    }
  }

  return (
    <main className="grid min-h-dvh bg-bg lg:grid-cols-[1fr_1fr]">
      <section className="relative hidden flex-col items-center justify-center overflow-hidden bg-azul-soft/50 p-12 text-center lg:flex" aria-hidden>
        <div className="pointer-events-none absolute left-1/2 top-[42%] size-[560px] -translate-x-1/2 -translate-y-1/2 rounded-full bg-[radial-gradient(circle,rgba(143,177,247,0.5),rgba(207,224,242,0.35)_45%,transparent_70%)]" />
        <div className="relative flex flex-col items-center">
          <Logo className="size-24 text-ink" listenClassName="text-azul" />
          <h2 className="font-display mt-24 max-w-[360px] text-[44px] font-extrabold leading-[1.1] tracking-[-0.03em] text-ink">Suas reuniões, resumidas.</h2>
          <p className="mt-5 max-w-[400px] text-[17px] leading-[1.55] text-ink-2">Transcrição em português, quem falou o quê, decisões e tarefas. Sem ninguém tomando nota.</p>
          <ul className="mt-16 flex flex-wrap justify-center gap-2">
            {["Separa cada falante", "Resume e lista tarefas", "Responde sobre o histórico"].map((t) => (
              <li key={t} className="flex items-center gap-1.5 rounded-full border border-azul-line bg-white px-3.5 py-1.5 text-[13px] font-bold text-azul-2">
                <span className="text-azul">✓</span> {t}
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="flex flex-col items-center justify-center px-4 py-10 sm:px-8">
        <Link href="/" className="mb-8 flex items-center gap-2.5 lg:hidden" aria-label="Ouvira, página inicial">
          <Logo variant="completo" className="h-9 w-auto text-ink" />
        </Link>
        <div className="w-full max-w-[480px] rounded-[28px] border border-line bg-white px-6 py-8 shadow-card sm:px-12 sm:py-11">
          <AppIcon className="mx-auto mb-5 hidden size-14 lg:grid" />
          {step === "start" ? (
            <>
              <div className="text-center">
                <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em] sm:text-[28px]">Entrar na Ouvira</h1>
                <p className="mx-auto mt-2 max-w-[340px] text-[15px] leading-[1.5] text-ink-2">Sem senha: entre com Google ou com um código no seu e-mail.</p>
              </div>

              {useRealGoogle ? (
                <div className="mt-7 flex min-h-[44px] justify-center">
                  <div ref={googleBox} className="w-full max-w-[360px]" />
                </div>
              ) : (
                <>
                  <button type="button" onClick={() => void googleDemo()} disabled={!!busy || !IS_DEMO} className="mt-7 flex h-[52px] w-full items-center justify-center gap-3 rounded-full border border-line bg-white text-[16px] font-bold transition-colors hover:bg-sand disabled:opacity-60">
                    {busy === "google" ? <Spinner /> : <GoogleG />} Entrar com Google
                  </button>
                  {!IS_DEMO && <p className="mt-2 text-center text-[13px] text-mute">Login com Google indisponível: defina NEXT_PUBLIC_GOOGLE_CLIENT_ID. Use o e-mail.</p>}
                </>
              )}

              <div className="my-6 flex items-center gap-3 text-[13px] text-mute" aria-hidden>
                <span className="h-px flex-1 bg-line" /> ou <span className="h-px flex-1 bg-line" />
              </div>

              <form onSubmit={sendEmail} noValidate>
                <label htmlFor="email" className="mb-2 block text-[14px] font-bold">E-mail</label>
                <div className="relative">
                  <MailIcon className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-dot" />
                  <input id="email" type="email" autoComplete="email" inputMode="email" placeholder="voce@empresa.com" value={email} onChange={(e) => { setEmail(e.target.value); setError(""); }} className={`${inputClass} pl-12`} aria-invalid={!!error || undefined} />
                </div>
                {IS_DEMO ? (
                  <div className="mt-4 grid h-[65px] place-items-center rounded-2xl border border-dashed border-line text-[12px] text-mute">Verificação anti-robô (Cloudflare Turnstile)</div>
                ) : TURNSTILE_KEY ? (
                  <div ref={mountTurnstile} className="mt-4 flex min-h-[65px] justify-center" />
                ) : null}
                {error && <Notice tone="error" className="mt-4">{error}</Notice>}
                <Button type="submit" size="lg" className="mt-5 w-full" disabled={!!busy}>
                  {busy === "email" ? <><Spinner /> Enviando…</> : "Enviar código"}
                </Button>
              </form>
            </>
          ) : (
            <>
              <div className="text-center">
                <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em] sm:text-[28px]">Digite o código</h1>
                <p className="mx-auto mt-2 max-w-[360px] text-[15px] leading-[1.5] text-ink-2">
                  Enviamos um código de 6 dígitos para <strong className="break-all text-ink">{email}</strong>. Ele vale por 10 minutos.
                </p>
              </div>
              {IS_DEMO && <Notice tone="info" className="mt-4">Modo demo: use o código <strong>{DEMO_CODE}</strong>.</Notice>}
              <div className="mt-6">
                <CodeInput value={code} onChange={(v) => { setCode(v); setCodeError(false); setError(""); }} onComplete={(v) => void verify(v)} invalid={codeError} disabled={busy === "code"} />
              </div>
              {error && <Notice tone="error" className="mt-4">{error}</Notice>}
              <Button size="lg" className="mt-6 w-full" disabled={code.length < 6 || busy === "code"} onClick={() => void verify(code)}>
                {busy === "code" ? <><Spinner /> Verificando…</> : "Entrar"}
              </Button>
              <div className="mt-5 flex flex-wrap items-center justify-between gap-2 text-[14px]">
                <button type="button" disabled={wait > 0 || busy === "email"} onClick={() => void sendEmail()} className="rounded-md font-semibold text-azul-2 hover:underline disabled:text-mute disabled:no-underline">
                  {wait > 0 ? `Reenviar código em ${wait} s` : "Reenviar código"}
                </button>
                <button type="button" onClick={() => { setStep("start"); setError(""); setCode(""); }} className="rounded-md font-semibold text-ink-2 hover:underline">
                  Trocar e-mail
                </button>
              </div>
            </>
          )}
          <div className="mt-8 rounded-2xl border border-line bg-bg p-4 text-[13px] leading-[1.5] text-ink-2 sm:p-5">
            <p className="mb-1 flex items-center gap-2 text-[14px] font-bold text-ink"><LockIcon className="size-4 shrink-0 text-azul" /> Seus dados, sob seu controle (LGPD)</p>
            O áudio é apagado assim que o processamento termina. Transcrições e resumos ficam só no seu perfil, e você pode exportar ou excluir tudo quando quiser.
          </div>
        </div>
        <p className="mt-6 max-w-[480px] text-center text-[13px] text-mute">
          Ao entrar, você concorda com os <Link href="/termos/" className="underline">Termos de Uso</Link> e a <Link href="/privacidade/" className="underline">Política de Privacidade</Link>.
        </p>
      </section>
    </main>
  );
}
