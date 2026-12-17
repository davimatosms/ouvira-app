// Atalho de teclado para começar e parar a gravação sem abrir o popup (#194).
// Funções puras: o service worker (background.ts) decide o que fazer, o popup reaproveita as mesmas regras.
import { MEETING_TYPES, type MeetingType, type RecState } from "./types";
import { detectPlatform } from "./util";

export const PLATAFORMAS_DE_REUNIAO = ["Google Meet", "Microsoft Teams", "Zoom"];

// detectPlatform fica em util.ts (#214); reexportada aqui para o background.
export { detectPlatform } from "./util";

/** Identifica a reunião pelo endereço sem a busca e o fragmento (ex.: meet.google.com/abc-defg-hij). */
export function chaveReuniao(url: string): string {
  try { const u = new URL(url); return u.origin + u.pathname; } catch { return ""; }
}

/** Título padrão da gravação: "Daily · 15/12/2026". */
export const tituloReuniao = (t: MeetingType, d = new Date()) =>
  `${MEETING_TYPES.find((x) => x.value === t)!.label} · ${d.toLocaleDateString("pt-BR")}`;

/**
 * Quem marcou "Já avisei" e gravou pelo popup, em chrome.storage.local["avisado"]. Vale para a mesma aba
 * e a mesma reunião: o atalho só grava direto quando os participantes já foram avisados.
 */
export interface Avisado { tabId: number; reuniao: string; meetingType: MeetingType; mic: boolean }

export type AcaoAtalho =
  | "parar"          // gravação em andamento
  | "gravar"         // já avisou nesta reunião: grava direto
  | "consentimento"  // ainda não avisou: abre o popup na tela "Avise os participantes"
  | "popup"          // sem login, enviando ou com envio pendente: o popup mostra o que fazer
  | "aba-invalida";  // aba que não dá para gravar: selo "!" por 3 s

export function decidirAtalho(o: {
  rec?: RecState; logado: boolean; tab?: { id?: number; url?: string }; avisado?: Avisado;
}): AcaoAtalho {
  const s = o.rec?.status;
  if (s === "recording" || s === "paused") return "parar";
  if (s === "uploading" || s === "error") return "popup";
  if (!o.logado) return "popup";
  if (o.tab?.id == null || !detectPlatform(o.tab.url ?? "").ok) return "aba-invalida";
  const a = o.avisado;
  if (a && a.tabId === o.tab.id && a.reuniao === chaveReuniao(o.tab.url!)) return "gravar";
  return "consentimento";
}

/** Atalho de pausar (#309, padrão Alt+Shift+P): pausa o que grava, retoma o que está pausado. */
export function decidirPausa(rec?: RecState): "pause" | "resume" | "nada" {
  if (rec?.status === "recording") return "pause";
  if (rec?.status === "paused") return "resume";
  return "nada";
}

/** Tecla atual de um comando do manifest ("" se a pessoa tirou a tecla em chrome://extensions/shortcuts). */
export const teclaDoComando = (comandos: { name?: string; shortcut?: string }[], nome: string) =>
  comandos.find((c) => c.name === nome)?.shortcut ?? "";

/** O popup abre direto na tela de consentimento quando o atalho pediu há menos de 1 min. */
export const ABRIR_CONSENT_MS = 60_000;
