// Quem pode mandar cada mensagem ao service worker (#308). O background só trata a mensagem se o
// remetente for o esperado: o documento offscreen, uma página da própria extensão (popup) ou o
// content script da aba que está gravando.
import type { Msg } from "./types";

type TipoBackground = Extract<Msg, { to: "background" }>["type"];

/** Só o documento offscreen manda estas (progresso do envio, ao vivo, nível do som...). */
const SO_DO_OFFSCREEN: ReadonlySet<TipoBackground> = new Set<TipoBackground>([
  "upload-progress", "upload-done", "upload-error", "upload-delayed",
  "live-on", "live-off", "sem-som", "selo", "nivel", "microfone-padrao", "falantes",
]);

/** O content script (pílula na página da reunião) só manda estas. */
const DO_CONTENT: ReadonlySet<TipoBackground> = new Set<TipoBackground>(["whoami", "stop", "pause", "resume"]);

/** Destas, o content script só manda as que mexem na gravação, e só da aba gravada. */
const MEXEM_NA_GRAVACAO: ReadonlySet<TipoBackground> = new Set<TipoBackground>(["stop", "pause", "resume"]);

export interface Remetente { id?: string; url?: string; tab?: { id?: number } }
export interface Contexto {
  /** `chrome.runtime.id`. */
  extensionId: string;
  /** Aba que está gravando (ou pausada), se houver. */
  tabGravada?: number;
}

export const MSG_REMETENTE_RECUSADO = "Remetente não permitido.";

const origem = (id: string) => `chrome-extension://${id}/`;
const caminho = (url: string | undefined, id: string) =>
  url?.startsWith(origem(id)) ? url.slice(origem(id).length).split(/[?#]/)[0] : undefined;

export function remetentePermitido(m: { to?: string; type?: string }, s: Remetente, ctx: Contexto): boolean {
  if (m?.to !== "background" || typeof m.type !== "string") return false;
  if (!s || s.id !== ctx.extensionId) return false;
  const tipo = m.type as TipoBackground;
  const pagina = caminho(s.url, ctx.extensionId); // página da extensão (popup, offscreen) ou undefined
  if (SO_DO_OFFSCREEN.has(tipo)) return pagina === "offscreen.html";
  if (pagina !== undefined) return pagina !== "offscreen.html"; // popup e outras páginas da extensão
  // Fora das páginas da extensão, só o content script numa aba.
  if (s.tab?.id == null || !DO_CONTENT.has(tipo)) return false;
  if (MEXEM_NA_GRAVACAO.has(tipo)) return ctx.tabGravada != null && s.tab.id === ctx.tabGravada;
  return true;
}
