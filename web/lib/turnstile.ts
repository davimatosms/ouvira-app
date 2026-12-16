/**
 * Turnstile (Cloudflare) fora do login: carrega o script uma vez e devolve o objeto global.
 * Usado pela lista de espera (#157) no modo "interaction-only": quase sempre invisível,
 * só aparece um desafio quando a Cloudflare desconfia de robô.
 */
export type Turnstile = {
  render: (el: HTMLElement, o: unknown) => string;
  reset: (id?: string) => void;
  remove?: (id?: string) => void;
};

export const TURNSTILE_SRC = "https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit";

export function loadTurnstile(): Promise<Turnstile> {
  const get = () => (window as unknown as { turnstile?: Turnstile }).turnstile;
  return new Promise((resolve, reject) => {
    const ready = get();
    if (ready) return resolve(ready);
    let s = document.querySelector<HTMLScriptElement>(`script[src="${TURNSTILE_SRC}"]`);
    if (!s) {
      s = document.createElement("script");
      s.src = TURNSTILE_SRC;
      s.async = true;
      document.head.appendChild(s);
    }
    s.addEventListener("load", () => {
      const v = get();
      if (v) resolve(v);
      else reject(new Error("script"));
    });
    s.addEventListener("error", () => reject(new Error("script")));
  });
}

/**
 * Espera o token por até `ms` milissegundos, conferindo a cada `passo`.
 * Sem token no prazo, devolve "" e o envio segue: a API decide se exige a verificação.
 */
export async function esperarToken(get: () => string, ms = 3000, passo = 100): Promise<string> {
  const fim = Date.now() + ms;
  for (;;) {
    const t = get();
    if (t) return t;
    if (Date.now() >= fim) return "";
    await new Promise((r) => setTimeout(r, passo));
  }
}
