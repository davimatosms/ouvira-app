// Ponte entre a extensão e o web para o captcha do login por e-mail (issue #73).
// A extensão abre /extensao/captcha/ com chrome.identity.launchWebAuthFlow e recebe o token
// do Turnstile de volta no fragmento do redirect_uri.

/** Id de extensão do Chrome: 32 letras de "a" a "p". */
const EXTENSION_HOST = /^[a-p]{32}\.chromiumapp\.org$/;

/**
 * Devolve o redirect_uri só quando ele é o endereço de volta de uma extensão
 * (https://<id>.chromiumapp.org/...). Qualquer outro endereço vira null, para que a página
 * não sirva de redirecionamento aberto nem entregue o token a outro site.
 */
export function extensionRedirect(raw: string | null): string | null {
  if (!raw) return null;
  let u: URL;
  try {
    u = new URL(raw);
  } catch {
    return null;
  }
  if (u.protocol !== "https:" || !EXTENSION_HOST.test(u.hostname) || u.username || u.password || u.port) return null;
  u.hash = "";
  return u.toString();
}

/** Endereço de volta para a extensão, com o token no fragmento (não vai para nenhum servidor). */
export const withTurnstile = (redirect: string, token: string) => `${redirect}#turnstile=${encodeURIComponent(token)}`;
