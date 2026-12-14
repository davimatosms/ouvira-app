"use client";

import { useEffect, useRef, useState } from "react";
import { Logo } from "@/components/ui/Logo";
import { IS_DEMO } from "@/lib/api";
import { extensionRedirect, withTurnstile } from "@/lib/extensao";
import { Notice, Spinner } from "./ui";

const TURNSTILE_KEY = process.env.NEXT_PUBLIC_TURNSTILE_SITE_KEY;
const TURNSTILE_SRC = "https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit";

type Turnstile = { render: (el: HTMLElement, o: unknown) => string };
type State = "carregando" | "widget" | "pronto" | "invalido" | "erro";

function loadTurnstile(): Promise<Turnstile> {
  const get = () => (window as unknown as { turnstile?: Turnstile }).turnstile;
  return new Promise((resolve, reject) => {
    const ready = get();
    if (ready) return resolve(ready);
    const s = document.createElement("script");
    s.src = TURNSTILE_SRC;
    s.async = true;
    s.addEventListener("load", () => {
      const t = get();
      if (t) resolve(t);
      else reject(new Error("turnstile"));
    });
    s.addEventListener("error", () => reject(new Error("turnstile")));
    document.head.appendChild(s);
  });
}

/**
 * Página que a extensão abre (launchWebAuthFlow) antes de pedir o código por e-mail: mostra só o
 * Turnstile e devolve o token para a extensão. Sem site key (demo ou local), volta na hora com token vazio.
 */
export function ExtensionCaptchaView() {
  const [state, setState] = useState<State>("carregando");
  const slot = useRef<HTMLDivElement>(null);

  useEffect(() => {
    let alive = true;
    const redirect = extensionRedirect(new URLSearchParams(window.location.search).get("redirect_uri"));
    const go = (token: string) => {
      if (!alive || !redirect) return;
      setState("pronto");
      window.location.replace(withTurnstile(redirect, token));
    };
    void Promise.resolve().then(() => {
      if (!alive) return;
      if (!redirect) return setState("invalido");
      if (IS_DEMO || !TURNSTILE_KEY) return go("");
      loadTurnstile().then(
        (t) => {
          if (!alive || !slot.current) return;
          setState("widget");
          t.render(slot.current, { sitekey: TURNSTILE_KEY, language: "pt-br", callback: go, "error-callback": () => alive && setState("erro") });
        },
        () => alive && setState("erro"),
      );
    });
    return () => {
      alive = false;
    };
  }, []);

  return (
    <main className="grid min-h-dvh place-items-center bg-nevoa px-5 py-10">
      <div className="w-full max-w-[420px] rounded-lg border border-line bg-white px-6 py-8 text-center sm:px-10">
        <Logo variant="completo" className="mx-auto mb-6 h-8 w-auto text-ink" />
        {state === "invalido" ? (
          <>
            <h1 className="font-display text-[24px] font-extrabold tracking-[-0.035em]">Link inválido</h1>
            <Notice tone="error" className="mt-4 text-left">Este endereço não veio da extensão da Ouvira. Abra a extensão e peça o código de novo.</Notice>
          </>
        ) : (
          <>
            <h1 className="font-display text-[24px] font-extrabold tracking-[-0.035em]">Confirme que você é uma pessoa</h1>
            <p className="mx-auto mt-2 max-w-[320px] text-[15px] leading-[1.5] text-ink-2">Depois disso, esta janela fecha sozinha e o código chega no seu e-mail.</p>
            <div ref={slot} className="mt-6 flex min-h-[65px] justify-center" />
            {state === "carregando" && (
              <p className="mt-2 flex items-center justify-center gap-2 text-[13px] text-mute">
                <Spinner /> Carregando a verificação…
              </p>
            )}
            {state === "pronto" && <p className="mt-2 text-[13px] text-mute">Pronto. Voltando para a extensão…</p>}
            {state === "erro" && <Notice tone="error" className="mt-4 text-left">Não foi possível carregar a verificação. Feche esta janela e tente de novo pela extensão.</Notice>}
          </>
        )}
      </div>
    </main>
  );
}
