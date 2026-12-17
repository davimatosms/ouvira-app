// Links para os Termos de uso e a Política de privacidade do app web (#359).
// As páginas são do export estático do Next (trailingSlash), por isso terminam em "/".
import { escHtml } from "./recentes";

export interface LinksLegais { termos: string; privacidade: string }

export const linksLegais = (appUrl: string): LinksLegais => {
  const base = appUrl.trim().replace(/\/+$/, "");
  return { termos: `${base}/termos/`, privacidade: `${base}/privacidade/` };
};

const link = (href: string, texto: string) =>
  `<a class="link" href="${escHtml(href)}" target="_blank" rel="noopener">${texto}</a>`;

/** Rodapé da tela Entrar, com os dois textos abrindo numa aba nova. */
export const rodapeEntrar = (appUrl: string) => {
  const l = linksLegais(appUrl);
  return `Ao entrar, você aceita os ${link(l.termos, "Termos de uso")} e a ${link(l.privacidade, "Política de privacidade")}.`;
};
