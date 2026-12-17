// Configuração da extensão. Nenhum segredo aqui: o client id do Google é público por natureza.
// Defina em build com variáveis do Vite (ex.: VITE_OUVIRA_API_URL=https://api.ouvira.app npm run build).
export const config = {
  /** URL base da API. Vazio = modo demo (sem rede). */
  apiUrl: (import.meta.env.VITE_OUVIRA_API_URL as string | undefined) ?? "",
  /** URL do app web, usada no link "Abrir na Ouvira". */
  appUrl: (import.meta.env.VITE_OUVIRA_APP_URL as string | undefined) ?? "http://localhost:3000",
  /**
   * Ligue (VITE_OUVIRA_TURNSTILE=1) quando a API tiver TURNSTILE_SECRET: antes de pedir o código por
   * e-mail, a extensão abre {appUrl}/extensao/captcha/ e recebe o token do Turnstile de volta.
   */
  turnstile: (import.meta.env.VITE_OUVIRA_TURNSTILE as string | undefined) === "1",
  /**
   * TODO: criar um OAuth Client ID do tipo "Web application" no Google Cloud e cadastrar como
   * redirect URI o valor de chrome.identity.getRedirectURL(). Enquanto for placeholder,
   * "Entrar com Google" só funciona em modo demo.
   */
  googleClientId: (import.meta.env.VITE_GOOGLE_CLIENT_ID as string | undefined) ?? "SEU_CLIENT_ID.apps.googleusercontent.com",
};
export const isDemo = () => !config.apiUrl;

/** O client id do Google já foi criado? O placeholder (ou vazio) diz que não (#338). */
export const googleConfigurado = (clientId: string) => {
  const id = clientId.trim();
  return !!id && !id.startsWith("SEU_CLIENT_ID");
};

/** "Entrar com Google" aparece no demo (entra como usuário demo) ou com o client id real. */
export const mostrarGoogle = (demo: boolean, clientId: string) => demo || googleConfigurado(clientId);
