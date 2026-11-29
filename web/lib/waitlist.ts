/** Validação simples de e-mail (cliente). A validação real fica no servidor. */
export function isValidEmail(value: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value.trim());
}

export type WaitlistResult = { ok: true } | { ok: false; message: string };

const API_URL = process.env.NEXT_PUBLIC_API_URL;

/**
 * Envio do e-mail para a lista de espera (`POST /api/waitlist`).
 * Sem `NEXT_PUBLIC_API_URL`, roda em modo demo: só simula o envio.
 */
export async function joinWaitlist(email: string): Promise<WaitlistResult> {
  if (!API_URL) {
    console.warn("[waitlist] NEXT_PUBLIC_API_URL não definida: modo demo, nada foi enviado.");
    await new Promise((resolve) => setTimeout(resolve, 700));
    return { ok: true };
  }

  try {
    const res = await fetch(`${API_URL.replace(/\/+$/, "")}/api/waitlist`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: email.trim(), source: "landing" }),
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
