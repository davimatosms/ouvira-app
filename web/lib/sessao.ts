/**
 * Renovação da sessão (issue #229). A API emite tokens de 7 dias e troca por um novo em
 * POST /api/auth/refresh. Funções puras (sem DOM nem rede) para dar para testar no Node.
 */
export const RENOVAR_ANTES_MS = 3 * 24 * 3600 * 1000;
/** Com a aba aberta, confere de novo a cada 3 horas. */
export const INTERVALO_CONFERIR_MS = 3 * 3600 * 1000;
/** Outra aba começou a renovar há menos disso: esta espera, para não pedir dois tokens ao mesmo tempo. */
export const TRAVA_MS = 30 * 1000;

/** `exp` do JWT em milissegundos, ou null se o token não for um JWT legível ou não tiver `exp`. */
export function vencimentoDoToken(token: string): number | null {
  const partes = token.split(".");
  if (partes.length !== 3) return null;
  try {
    const b64 = partes[1].replace(/-/g, "+").replace(/_/g, "/");
    const json = JSON.parse(atob(b64 + "=".repeat((4 - (b64.length % 4)) % 4))) as { exp?: unknown };
    return typeof json.exp === "number" && Number.isFinite(json.exp) ? json.exp * 1000 : null;
  } catch {
    return null;
  }
}

/** Renova quando faltam menos de 3 dias. Token já vencido não renova (a API devolveria 401; o fluxo de 401 já cuida). */
export function precisaRenovar(token: string | null, agora: number): boolean {
  if (!token) return false;
  const exp = vencimentoDoToken(token);
  return exp !== null && exp > agora && exp - agora < RENOVAR_ANTES_MS;
}

/** Outra aba marcou que está renovando há menos de 30 s? */
export function travaAtiva(marca: string | null, agora: number): boolean {
  const t = Number(marca);
  return !!marca && Number.isFinite(t) && agora - t >= 0 && agora - t < TRAVA_MS;
}
