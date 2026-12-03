/** Convites do beta fechado (etapa 10). Contrato: docs/api-contrato.md, "Beta fechado". */

export type InviteError = "INVITE_INVALID" | "INVITE_EXPIRED" | "INVITE_ALREADY_USED" | "INVITE_REQUIRED" | "INVITE_EMAIL_MISMATCH";

/**
 * `code` de um 403 do login -> estado da tela. Tolerante: NOT_INVITED_YET (antigo) e qualquer código
 * desconhecido viram INVITE_REQUIRED (mensagem genérica, sem revelar quem está na lista).
 */
export function inviteErrorOf(status: number, code: string | undefined): InviteError | null {
  if (status !== 403 || !code) return null;
  if (code === "INVITE_INVALID" || code === "INVITE_EXPIRED" || code === "INVITE_ALREADY_USED" || code === "INVITE_EMAIL_MISMATCH") return code;
  return "INVITE_REQUIRED";
}

/** Normaliza o que a pessoa digita: maiúsculas, sem espaços (a API aceita com ou sem hífens). */
export const normalizeInvite = (c: string) => c.toUpperCase().replace(/\s+/g, "").trim();
/** 16 letras/números em 4 grupos (ABCD-EFGH-JKMN-PQRS). */
export const looksLikeInvite = (c: string) => /^[A-Z0-9]{16}$/.test(normalizeInvite(c).replace(/-/g, ""));

const PENDING = "ouvira.invite";

function ss(): Storage | null {
  try {
    return typeof window === "undefined" ? null : window.sessionStorage;
  } catch {
    return null;
  }
}

/** Convite digitado ou vindo do link, ainda não gasto: vai junto do login, que é quando a conta é criada. */
export function pendingInvite(): string | null {
  try {
    return ss()?.getItem(PENDING) ?? null;
  } catch {
    return null;
  }
}
export function setPendingInvite(code: string | null) {
  try {
    if (code) ss()?.setItem(PENDING, code);
    else ss()?.removeItem(PENDING);
  } catch {}
}
