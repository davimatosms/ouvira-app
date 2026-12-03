"use client";

import Link from "next/link";
import { LinkIcon } from "./icons";
import { BrandMark, Button, Notice, inputClass } from "./ui";
import { ClockIcon, UserIcon } from "./icons";
import { MailIcon } from "@/components/ui/icons";
import { IS_DEMO } from "@/lib/api";
import { cx } from "@/components/ui/primitives";

/** Selo "BETA FECHADO" do topo dos cards (quadros 01 e 03 da página 10 · Beta fechado). */
export function BetaPill({ children = "Beta fechado" }: { children?: string }) {
  return <span className="mx-auto mb-4 inline-flex h-[26px] items-center rounded-full border border-azul-line bg-azul-soft px-3.5 text-[12px] font-bold uppercase tracking-[0.06em] text-azul-2">{children}</span>;
}

/** X-Request-Id discreto nas telas de erro, para o suporte achar a requisição nos logs. */
export function RequestId({ id, className }: { id: string; className?: string }) {
  if (!id) return null;
  return <span className={cx("mt-1.5 block select-all text-[12px] text-mute [overflow-wrap:anywhere]", className)}>Código para o suporte: <span className="font-mono">{id}</span></span>;
}

/** Quadros 01 (entrada) e 03 (convite inválido). O código é conferido pela API no login. */
export function InviteEntry({ code, onCode, onSubmit, error, onLogin, requestId }: { code: string; onCode: (v: string) => void; onSubmit: () => void; error: string; onLogin: () => void; requestId?: string }) {
  return (
    <>
      <div className="text-center">
        <BetaPill />
        <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em] sm:text-[28px]">Entre com seu convite</h1>
        <p className="mx-auto mt-2 max-w-[360px] text-[15px] leading-[1.5] text-ink-2">Digite o código que chegou no seu e-mail. Se você abriu o link do convite, ele já vem preenchido.</p>
      </div>
      <form
        className="mt-7"
        noValidate
        onSubmit={(e) => {
          e.preventDefault();
          onSubmit();
        }}
      >
        <label htmlFor="convite" className="mb-2 block text-[14px] font-bold">Código do convite</label>
        <div className="relative">
          <LinkIcon className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-dot" />
          <input
            id="convite"
            autoComplete="off"
            autoCapitalize="characters"
            spellCheck={false}
            placeholder="ABCD-EFGH-JKMN-PQRS"
            value={code}
            onChange={(e) => onCode(e.target.value)}
            aria-invalid={!!error || undefined}
            aria-describedby={error ? "convite-erro" : undefined}
            className={cx(inputClass, "pl-12 font-semibold uppercase tracking-[0.04em]", error && "border-err focus:border-err focus:ring-err-soft")}
          />
        </div>
        {error && (
          <p id="convite-erro" role="alert" className="mt-2 text-[13px] font-medium text-err">
            {error}
            {requestId && <RequestId id={requestId} />}
          </p>
        )}
        {IS_DEMO && <Notice tone="info" className="mt-4">Modo demo: qualquer código de 16 letras e números vale (ex. <strong>BETA-OUVI-RA26-TEST</strong>). Com EXPIRA, USADO ou OUTRO no código, você vê os outros estados ao entrar.</Notice>}
        <Button type="submit" size="lg" className="mt-5 w-full" disabled={!code.trim()}>
          Continuar com este convite
        </Button>
      </form>
      <div className="my-6 flex items-center gap-3 text-[13px] text-mute" aria-hidden>
        <span className="h-px flex-1 bg-line" /> ou <span className="h-px flex-1 bg-line" />
      </div>
      <div className="flex flex-col items-center gap-3 text-[14px]">
        <button type="button" onClick={onLogin} className="rounded-md font-semibold text-azul-2 hover:underline">Já tenho conta: entrar com e-mail ou Google</button>
        <Link href="/#lista" className="rounded-md font-semibold text-ink-2 hover:underline">Ainda sem convite? Entrar na lista de espera</Link>
      </div>
    </>
  );
}

type Tone = "warn" | "info";
function StateIcon({ tone, children }: { tone: Tone; children: React.ReactNode }) {
  return <span className={cx("mx-auto mb-5 grid size-16 place-items-center rounded-full", tone === "warn" ? "bg-warn-soft text-warn" : "bg-azul-soft text-azul")}>{children}</span>;
}

const support = (id?: string) => (id ? <RequestId id={id} className="mt-5" /> : null);

/** Quadros 04 (expirado), 05 (já usado), 06 (beta fechado: INVITE_REQUIRED) e 06b (outro e-mail). */
export function InviteState({ kind, email, requestId, onRetry, onLogin }: { kind: "expired" | "used" | "required" | "mismatch"; email?: string; requestId?: string; onRetry: () => void; onLogin: () => void }) {
  if (kind === "expired")
    return (
      <div className="text-center">
        <StateIcon tone="warn"><ClockIcon className="size-8" /></StateIcon>
        <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em]">Este convite expirou</h1>
        <p className="mx-auto mt-2 max-w-[360px] text-[15px] leading-[1.5] text-ink-2">Convites valem 14 dias. Peça um novo para a equipe respondendo o e-mail do convite.</p>
        <Button size="lg" className="mt-7 w-full" onClick={onRetry}>Tentar outro código</Button>
        <Button variant="secondary" size="lg" className="mt-3 w-full" onClick={onLogin}>Já tenho conta: entrar</Button>
        {support(requestId)}
      </div>
    );
  if (kind === "used")
    return (
      <div className="text-center">
        <StateIcon tone="info"><UserIcon className="size-8" /></StateIcon>
        <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em]">Este convite já foi usado</h1>
        <p className="mx-auto mt-2 max-w-[360px] text-[15px] leading-[1.5] text-ink-2">Cada convite vale para uma conta. Se foi você, entre com o mesmo e-mail ou Google que usou da primeira vez.</p>
        <Button size="lg" className="mt-7 w-full" onClick={onLogin}>Entrar na minha conta</Button>
        <Button variant="secondary" size="lg" className="mt-3 w-full" onClick={onRetry}>Tentar outro código</Button>
        {support(requestId)}
      </div>
    );
  if (kind === "mismatch")
    return (
      <div className="text-center">
        <StateIcon tone="warn"><MailIcon className="size-8" /></StateIcon>
        <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em]">Este convite foi enviado para outro e-mail</h1>
        <p className="mx-auto mt-2 max-w-[380px] text-[15px] leading-[1.5] text-ink-2">
          {email ? <>Você tentou entrar com <strong className="break-all text-ink">{email}</strong>. </> : null}Entre com o e-mail (ou a conta Google) que recebeu o convite.
        </p>
        <Button size="lg" className="mt-7 w-full" onClick={onLogin}>Entrar com o e-mail certo</Button>
        <Button variant="secondary" size="lg" className="mt-3 w-full" onClick={onRetry}>Tentar outro código</Button>
        {support(requestId)}
      </div>
    );
  return (
    <div className="text-center">
      <BrandMark size={128} className="mb-5" />
      <h1 className="font-display text-[26px] font-extrabold tracking-[-0.035em]">O Ouvira está em beta fechado</h1>
      <p className="mx-auto mt-2 max-w-[360px] text-[15px] leading-[1.5] text-ink-2">Se você estiver na lista, vai receber o convite por e-mail. Abrimos vagas aos poucos para caber na cota gratuita de IA.</p>
      <Link href="/#lista" className="mt-7 flex h-12 w-full items-center justify-center rounded-full bg-azul text-[16px] font-bold text-white hover:bg-azul-2">Entrar na lista de espera</Link>
      <Button variant="secondary" size="lg" className="mt-3 w-full" onClick={onRetry}>Tenho um convite</Button>
      <button type="button" onClick={onLogin} className="mt-5 rounded-md text-[14px] font-semibold text-azul-2 hover:underline">Usar outro e-mail</button>
      {support(requestId)}
    </div>
  );
}
