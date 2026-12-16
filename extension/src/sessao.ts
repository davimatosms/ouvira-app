// Renovação da sessão (#230). A API emite tokens de 7 dias e troca por um novo em POST /api/auth/refresh.
// Funções puras, para dar para testar sem chrome.* nem rede.

/** Renova quando faltam menos de 3 dias. */
export const RENOVAR_ANTES_MS = 3 * 24 * 3600 * 1000;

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

/** Faltam menos de 3 dias e o token ainda vale? (Vencido a API recusa com 401, e o aviso de sessão expirada já cuida.) */
export function precisaRenovar(token: string | null, agora: number): boolean {
  if (!token) return false;
  const exp = vencimentoDoToken(token);
  return exp !== null && exp > agora && exp - agora < RENOVAR_ANTES_MS;
}
