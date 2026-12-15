/**
 * Texto de espera para respostas 429. A API manda `Retry-After` em segundos (ou, pela RFC, uma data HTTP).
 * Sem dependências e só com sintaxe de tipos apagável, para o `node --test` importar direto (scripts/espera.test.mjs).
 */

/** Texto de hoje para 429 sem `Retry-After`. */
export const MSG_429 = "Muitas tentativas seguidas. Espere um minuto e tente de novo.";

/** "40 segundos", "1 minuto", "12 minutos", "1 hora". `null` se o cabeçalho faltar ou não fizer sentido. */
export function tempoDeEspera(retryAfter: string | null | undefined, agora: number = Date.now()): string | null {
  const v = retryAfter?.trim();
  if (!v) return null;
  const seg = /^\d+$/.test(v) ? Number(v) : (Date.parse(v) - agora) / 1000;
  if (!Number.isFinite(seg) || seg <= 0) return null;
  const s = Math.ceil(seg);
  if (s < 60) return `${s} ${s === 1 ? "segundo" : "segundos"}`;
  const min = Math.ceil(s / 60);
  if (min < 60) return `${min} ${min === 1 ? "minuto" : "minutos"}`;
  const h = Math.ceil(min / 60);
  return `${h} ${h === 1 ? "hora" : "horas"}`;
}

/**
 * Mensagem do 429: com `Retry-After`, a `message` da API (ou um texto genérico) mais quando dá para tentar de novo.
 * Sem `Retry-After`, `semTempo` (o texto de hoje de quem chama; por padrão, MSG_429).
 */
export function mensagem429(message: string | null | undefined, retryAfter: string | null | undefined, semTempo: string = MSG_429, agora: number = Date.now()): string {
  const t = tempoDeEspera(retryAfter, agora);
  if (!t) return semTempo;
  const base = message?.trim() || "Muitas tentativas seguidas.";
  return `${base} Você pode tentar de novo em ${t}.`;
}
