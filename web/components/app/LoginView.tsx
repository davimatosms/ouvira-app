"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { MailIcon } from "@/components/ui/icons";
import { ApiError, IS_DEMO, api, getToken } from "@/lib/api";
import { isValidEmail } from "@/lib/waitlist";
import { CodeInput } from "./CodeInput";
import { GoogleG } from "./icons";
import { Button, Mascot, Notice, Spinner, inputClass } from "./ui";
import { DEMO_CODE } from "@/lib/demo";
import type { User } from "@/lib/types";

const GOOGLE_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID;

type GIS = { accounts: { id: { initialize: (c: unknown) => void; prompt: () => void } } };

function loadGoogle(): Promise<GIS> {
  return new Promise((resolve, reject) => {
    const w = window as unknown as { google?: GIS };
    if (w.google) return resolve(w.google);
    const s = document.createElement("script");
    s.src = "https://accounts.google.com/gsi/client";
    s.async = true;
    s.onload = () => (w.google ? resolve(w.google) : reject(new Error("gis")));
    s.onerror = () => reject(new Error("gis"));
    document.head.appendChild(s);
  });
}

export function LoginView() {
  const router = useRouter();
  const [step, setStep] = useState<"start" | "code">("start");
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState<"" | "google" | "email" | "code">("");
  const [error, setError] = useState("");
  const [codeError, setCodeError] = useState(false);
  const [wait, setWait] = useState(0);

  useEffect(() => {
    if (getToken()) router.replace("/app/");
  }, [router]);

  useEffect(() => {
    if (wait <= 0) return;
    const t = setTimeout(() => setWait((w) => w - 1), 1000);
    return () => clearTimeout(t);
  }, [wait]);

  function done(u: User) {
    router.replace(u.name ? "/app/" : "/app/boas-vindas/");
  }

  async function google() {
    setError("");
    setBusy("google");
    try {
      if (IS_DEMO || !GOOGLE_ID) {
        done(await api.loginGoogle("demo"));
        return;
      }
      const g = await loadGoogle();
      g.accounts.id.initialize({
        client_id: GOOGLE_ID,
        callback: async (r: { credential: string }) => {
          try {
            done(await api.loginGoogle(r.credential));
          } catch (e) {
            setError(e instanceof ApiError ? e.message : "Não foi possível entrar com o Google.");
            setBusy("");
          }
        },
      });
      g.accounts.id.prompt();
      setTimeout(() => setBusy(""), 1500);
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
    setError("");
    setBusy("email");
    try {
      await api.emailStart(email.trim(), "");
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
      <section className="relative hidden flex-col justify-between overflow-hidden bg-[linear-gradient(135deg,#CC4A14,#8F300A)] p-12 text-white lg:flex" aria-hidden>
        <div className="flex items-center gap-2.5">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/icon-96.webp" alt="" width={40} height={40} className="size-10" />
          <span className="text-[22px] font-extrabold tracking-[-0.03em]">Ouvira</span>
        </div>
        <div>
          <Mascot kind="sentado" size={230} className="mx-0" />
          <h2 className="mt-6 text-[44px] font-extrabold leading-[1.1] tracking-[-0.03em]">Suas reuniões, resumidas.</h2>
          <p className="mt-4 max-w-[420px] text-[17px] leading-[1.5] text-terra-soft">Transcrição em português, quem falou o quê, decisões e tarefas. Sem ninguém tomando nota.</p>
        </div>
        <p className="text-[14px] text-terra-line">Separa cada falante · Resume e lista tarefas · Responde sobre o histórico</p>
      </section>

      <section className="flex flex-col items-center justify-center px-5 py-10">
        <Link href="/" className="mb-8 flex items-center gap-2.5 lg:hidden" aria-label="Ouvira, página inicial">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/icon-96.webp" alt="" width={40} height={40} className="size-10" />
          <span className="text-[22px] font-extrabold tracking-[-0.03em]">Ouvira</span>
        </Link>
        <div className="w-full max-w-[440px] rounded-[28px] border border-line bg-white p-7 shadow-card sm:p-10">
          {step === "start" ? (
            <>
              <h1 className="text-[28px] font-extrabold tracking-[-0.03em]">Entrar na Ouvira</h1>
              <p className="mt-2 text-[15px] text-ink-2">Sem senha. Use sua conta Google ou receba um código por e-mail.</p>

              <button type="button" onClick={() => void google()} disabled={!!busy} className="mt-7 flex h-[52px] w-full items-center justify-center gap-3 rounded-full border border-line bg-white text-[16px] font-bold transition-colors hover:bg-sand disabled:opacity-60">
                {busy === "google" ? <Spinner /> : <GoogleG />} Entrar com Google
              </button>

              <div className="my-6 flex items-center gap-3 text-[13px] text-mute" aria-hidden>
                <span className="h-px flex-1 bg-line" /> ou entre com seu e-mail <span className="h-px flex-1 bg-line" />
              </div>

              <form onSubmit={sendEmail} noValidate>
                <label htmlFor="email" className="mb-2 block text-[14px] font-bold">E-mail</label>
                <div className="relative">
                  <MailIcon className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-dot" />
                  <input id="email" type="email" autoComplete="email" inputMode="email" placeholder="voce@empresa.com" value={email} onChange={(e) => { setEmail(e.target.value); setError(""); }} className={`${inputClass} pl-12`} aria-invalid={!!error || undefined} />
                </div>
                {/* Cloudflare Turnstile: o widget entra aqui quando houver a chave do site. */}
                <div id="turnstile-slot" data-sitekey="" className="mt-4 grid h-[65px] place-items-center rounded-2xl border border-dashed border-line text-[12px] text-mute">
                  Verificação anti-robô (Cloudflare Turnstile)
                </div>
                {error && <Notice tone="error" className="mt-4">{error}</Notice>}
                <Button type="submit" size="lg" className="mt-5 w-full" disabled={!!busy}>
                  {busy === "email" ? <><Spinner /> Enviando…</> : "Enviar código"}
                </Button>
              </form>
            </>
          ) : (
            <>
              <h1 className="text-[28px] font-extrabold tracking-[-0.03em]">Digite o código</h1>
              <p className="mt-2 text-[15px] leading-[1.5] text-ink-2">
                Enviamos um código de 6 dígitos para <strong className="text-ink">{email}</strong>. Ele vale por 10 minutos.
              </p>
              {IS_DEMO && <Notice tone="info" className="mt-4">Modo demo: use o código <strong>{DEMO_CODE}</strong>.</Notice>}
              <div className="mt-6">
                <CodeInput value={code} onChange={(v) => { setCode(v); setCodeError(false); setError(""); }} onComplete={(v) => void verify(v)} invalid={codeError} disabled={busy === "code"} />
              </div>
              {error && <Notice tone="error" className="mt-4">{error}</Notice>}
              <Button size="lg" className="mt-6 w-full" disabled={code.length < 6 || busy === "code"} onClick={() => void verify(code)}>
                {busy === "code" ? <><Spinner /> Verificando…</> : "Entrar"}
              </Button>
              <div className="mt-5 flex flex-wrap items-center justify-between gap-2 text-[14px]">
                <button type="button" disabled={wait > 0 || busy === "email"} onClick={() => void sendEmail()} className="rounded-md font-semibold text-terra-dark hover:underline disabled:text-mute disabled:no-underline">
                  {wait > 0 ? `Reenviar código em ${wait} s` : "Reenviar código"}
                </button>
                <button type="button" onClick={() => { setStep("start"); setError(""); setCode(""); }} className="rounded-md font-semibold text-ink-2 hover:underline">
                  Trocar e-mail
                </button>
              </div>
            </>
          )}
          <div className="mt-8 rounded-2xl bg-bg p-4 text-[13px] leading-[1.5] text-ink-2">
            <strong className="text-ink">Seus dados, sob seu controle (LGPD).</strong> O áudio é apagado assim que o processamento termina. Transcrições e resumos ficam só no seu perfil.
          </div>
        </div>
        <p className="mt-6 max-w-[440px] text-center text-[13px] text-mute">
          Ao entrar, você concorda com os <Link href="/termos/" className="underline">Termos de Uso</Link> e a <Link href="/privacidade/" className="underline">Política de Privacidade</Link>.
        </p>
      </section>
    </main>
  );
}
