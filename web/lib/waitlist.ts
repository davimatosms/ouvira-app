/** Validação simples de e-mail (cliente). A validação real fica no servidor. */
export function isValidEmail(value: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value.trim());
}

export type WaitlistResult = { ok: true } | { ok: false; message: string };

/**
 * Envio do e-mail para a lista de espera.
 *
 * TODO: ligar à API (`POST /api/waitlist`, tabela `waitlist` no Postgres, com
 * confirmação por e-mail). Por enquanto só simula o envio, sem backend.
 *
 *   const res = await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/waitlist`, {
 *     method: "POST",
 *     headers: { "Content-Type": "application/json" },
 *     body: JSON.stringify({ email }),
 *   });
 *   if (!res.ok) return { ok: false, message: "Não deu certo. Tente de novo." };
 */
export async function joinWaitlist(email: string): Promise<WaitlistResult> {
  void email;
  await new Promise((resolve) => setTimeout(resolve, 700));
  return { ok: true };
}
