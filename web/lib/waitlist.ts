/** Validação simples de e-mail (cliente). A validação real fica no servidor. */
export function isValidEmail(value: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value.trim());
}

export type WaitlistResult = { ok: true } | { ok: false; message: string };

const API_URL = process.env.NEXT_PUBLIC_API_URL;

/** Só [a-z0-9._-], minúsculas, até 40 caracteres; vazio vira "". */
export function sanitizeSource(raw: string): string {
  return raw.trim().toLowerCase().replace(/[^a-z0-9._-]/g, "").slice(0, 40);
}

/** Origem do cadastro: `utm_source` da URL, senão o host de quem indicou (document.referrer), senão "direto". */
export function detectSource(): string {
  if (typeof window === "undefined") return "direto";
  try {
    const utm = sanitizeSource(new URLSearchParams(window.location.search).get("utm_source") ?? "");
    if (utm) return utm;
    if (document.referrer) {
      const host = sanitizeSource(new URL(document.referrer).hostname.replace(/^www\./, ""));
      if (host && new URL(document.referrer).hostname !== window.location.hostname) return host;
    }
  } catch {
    /* URL inesperada: cai no padrão */
  }
  return "direto";
}

/** Dados de origem enviados com o cadastro. */
export type WaitlistOrigin = {
  source: string;
  utmMedium?: string;
  utmCampaign?: string;
  /** Host do site que trouxe a pessoa (só quando é outro site). */
  referrer?: string;
  /** Código de indicação de quem mandou o link (`?ref=`). */
  ref?: string;
};

/** Código de indicação da URL: minúsculas, só letras e números, 4 a 16 caracteres; fora disso é ignorado. */
export function sanitizeRef(raw: string): string {
  const v = raw.trim().toLowerCase();
  return /^[a-z0-9]{4,16}$/.test(v) ? v : "";
}

/** Origem completa: utm_source/utm_medium/utm_campaign da URL e o host de quem indicou. */
export function detectOrigin(): WaitlistOrigin {
  const origin: WaitlistOrigin = { source: detectSource() };
  if (typeof window === "undefined") return origin;
  try {
    const params = new URLSearchParams(window.location.search);
    const medium = sanitizeSource(params.get("utm_medium") ?? "");
    const campaign = sanitizeSource(params.get("utm_campaign") ?? "");
    if (medium) origin.utmMedium = medium;
    if (campaign) origin.utmCampaign = campaign;
    const ref = sanitizeRef(params.get("ref") ?? "");
    if (ref) origin.ref = ref;
    if (document.referrer) {
      const url = new URL(document.referrer);
      if (url.hostname !== window.location.hostname) origin.referrer = url.hostname.replace(/^www\./, "");
    }
  } catch {
    /* URL inesperada: fica só a origem */
  }
  return origin;
}

/** Corpo do `POST /api/waitlist`: e-mail, origem e, quando houver, o token do Turnstile (#157). */
export function corpoDaLista(email: string, origin: WaitlistOrigin, turnstileToken?: string) {
  return { email: email.trim(), ...origin, ...(turnstileToken ? { turnstileToken } : {}) };
}

/**
 * Envio do e-mail para a lista de espera (`POST /api/waitlist`).
 * Sem `NEXT_PUBLIC_API_URL`, roda em modo demo: só simula o envio.
 */
export async function joinWaitlist(email: string, turnstileToken?: string): Promise<WaitlistResult> {
  if (!API_URL) {
    console.warn("[waitlist] NEXT_PUBLIC_API_URL não definida: modo demo, nada foi enviado.");
    await new Promise((resolve) => setTimeout(resolve, 700));
    return { ok: true };
  }

  try {
    const res = await fetch(`${API_URL.replace(/\/+$/, "")}/api/waitlist`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(corpoDaLista(email, detectOrigin(), turnstileToken)),
    });
    if (res.ok) return { ok: true };
    if (res.status === 400) {
      const body = await res.json().catch(() => null);
      return { ok: false, message: body?.message ?? "Esse e-mail não parece válido." };
    }
    if (res.status === 429) {
      return { ok: false, message: "Muitas tentativas. Espere um minuto e tente de novo." };
    }
    return { ok: false, message: "Não deu certo. Tente de novo em instantes." };
  } catch {
    return { ok: false, message: "Sem conexão com o servidor. Confira sua internet e tente de novo." };
  }
}

/** Vaga confirmada: o link de indicação, as indicações que já confirmaram e a posição na fila (null se já foi convidada). */
export type WaitlistConfirmed = { refCode: string; referrals: number; position: number | null };

export type WaitlistConfirmResult =
  | ({ state: "confirmed" } & WaitlistConfirmed)
  | { state: "invalid" }
  | { state: "error" };

/** Link de indicação de quem confirmou a vaga. */
export function referralLink(refCode: string): string {
  const base = typeof window === "undefined" ? "https://ouvira.matosstudio.tech" : window.location.origin;
  return `${base}/?ref=${encodeURIComponent(refCode)}`;
}

/**
 * Confirma a vaga na lista de espera com o token do e-mail (`GET /api/waitlist/confirm?token=`).
 * Pede JSON: abrir a mesma rota direto no navegador leva para esta página.
 * Sem `NEXT_PUBLIC_API_URL`, roda em modo demo: qualquer token confirma.
 */
export async function confirmWaitlist(token: string): Promise<WaitlistConfirmResult> {
  if (!token.trim()) return { state: "invalid" };
  if (!API_URL) {
    console.warn("[waitlist] NEXT_PUBLIC_API_URL não definida: modo demo, nada foi confirmado.");
    await new Promise((resolve) => setTimeout(resolve, 500));
    return { state: "confirmed", refCode: "demo2345", referrals: 1, position: 12 };
  }
  try {
    const url = `${API_URL.replace(/\/+$/, "")}/api/waitlist/confirm?token=${encodeURIComponent(token.trim())}`;
    const res = await fetch(url, { headers: { Accept: "application/json" } });
    if (res.ok) {
      const body = await res.json().catch(() => null);
      return {
        state: "confirmed",
        refCode: typeof body?.refCode === "string" ? body.refCode : "",
        referrals: typeof body?.referrals === "number" ? body.referrals : 0,
        position: typeof body?.position === "number" ? body.position : null,
      };
    }
    if (res.status === 404 || res.status === 400) return { state: "invalid" };
    return { state: "error" };
  } catch {
    return { state: "error" };
  }
}
