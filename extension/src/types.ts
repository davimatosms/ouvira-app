export type MeetingType = "geral" | "daily" | "1:1" | "entrevista" | "aula" | "cliente";
export const MEETING_TYPES: { value: MeetingType; label: string }[] = [
  { value: "geral", label: "Reunião geral" },
  { value: "daily", label: "Daily" },
  { value: "1:1", label: "1:1" },
  { value: "entrevista", label: "Entrevista" },
  { value: "aula", label: "Aula" },
  { value: "cliente", label: "Cliente" },
];

export interface User { id: string; name: string | null; email: string; avatarUrl: string | null }
export interface Auth { token: string; user: User }
/** Uso que vem em `GET /api/me`. `minutesToday` e `dailyLimit` são o teto do dia (#455); API antiga não manda. */
export interface Usage { minutesUsed: number; minutesLimit: number; minutesToday?: number; dailyLimit?: number }

/** Minutos que restam hoje, pela conta que a API usa para recusar o envio (#474). null sem o teto do dia. */
export function restamHoje(u: Usage | null | undefined): number | null {
  if (!u || !Number.isFinite(u.dailyLimit) || !u.dailyLimit || u.dailyLimit <= 0) return null;
  const hoje = Number.isFinite(u.minutesToday) ? Math.max(0, u.minutesToday ?? 0) : 0;
  return Math.max(0, Math.floor(u.dailyLimit - hoje));
}

/**
 * Quanto falta da cota, em ms, para a pílula avisar (#215): o menor entre o que resta do mês e o que resta
 * hoje (#474), porque o envio recusa o que passar de qualquer um dos dois. Sem limite nenhum = undefined.
 */
export function cotaRestanteMs(u: Usage | null | undefined): number | undefined {
  if (!u) return undefined;
  const mes = Number.isFinite(u.minutesLimit) && u.minutesLimit > 0 ? Math.max(0, u.minutesLimit - u.minutesUsed) : undefined;
  const dia = restamHoje(u) ?? undefined;
  if (mes === undefined && dia === undefined) return undefined;
  return Math.min(mes ?? Infinity, dia ?? Infinity) * 60_000;
}

export type RecStatus = "recording" | "paused" | "uploading" | "done" | "error";
/** Estado da gravação, guardado em chrome.storage.local["rec"] e lido por popup, pílula e service worker. */
export interface RecState {
  status: RecStatus;
  tabId: number;
  platform: string;
  title: string;
  type: MeetingType;
  startedAt: number;      // ms epoch do início do trecho atual
  accumulatedMs: number;  // tempo já gravado antes do trecho atual
  progress: number;       // 0..1 do upload
  uploadedBytes: number;
  totalBytes: number;
  meetingId?: string;
  error?: string;
  /** Plano pago: o áudio está indo em trechos para a reunião ao vivo `meetingId` (#141). */
  live?: boolean;
  /** O envio ao vivo parou com este motivo; a gravação segue e vai inteira no fim. */
  liveError?: string;
  /** O envio falhou depois de gravar: o áudio continua no offscreen e dá para tentar de novo (#169). */
  retryable?: boolean;
  /** 60 s seguidos sem som na aba e no microfone: pílula e popup avisam (#195). */
  semSom?: boolean;
  /** #185: envio adiado pelo limite da API; tenta de novo neste horário (ms). */
  adiadoAte?: number;
  /** #185: endereço (blob:) da gravação guardada no documento offscreen, para baixar o arquivo. */
  downloadUrl?: string;
  /** #215: minutos que faltavam no plano quando a gravação começou, em ms. Sem limite = ausente. */
  cotaMs?: number;
  /** #432: e-mail da conta logada quando a gravação começou. Só ela pode reenviar o áudio. */
  conta?: string;
}

export const elapsedMs = (s: RecState, now = Date.now()) =>
  s.accumulatedMs + (s.status === "recording" ? now - s.startedAt : 0);

/**
 * Login por e-mail em andamento, em chrome.storage.local["loginPendente"]. O pedido do código roda no
 * service worker (a verificação anti-robô abre uma janela e fecha o popup); sentAt 0 = ainda pedindo.
 */
export interface LoginPendente {
  email: string;
  sentAt: number;
  /** #428: quando o pedido começou, para o popup reaberto segurar o botão enquanto ele anda. */
  pedidoEm?: number;
  /** #428: o pedido falhou com esta mensagem; o popup reaberto mostra uma vez e limpa. */
  erro?: string;
}
export const MSG_SEM_SOM = "Não estamos ouvindo nada. Confira se o som da reunião está ligado.";

export const LOGIN_PENDENTE_MS = 10 * 60_000;

// Mensagens
export type Msg =
  | { to: "background"; type: "start"; streamId: string; tabId: number; platform: string; title: string; meetingType: MeetingType; mic: boolean }
  | { to: "background"; type: "pause" | "resume" | "stop" | "dismiss" | "retry-upload" | "discard" }
  | { to: "offscreen"; type: "start"; streamId: string; mic: boolean; micId?: string; token: string | null; apiUrl: string; title: string; meetingType: MeetingType }
  | { to: "offscreen"; type: "pause" | "resume" }
  | { to: "offscreen"; type: "discard"; token: string | null }
  | { to: "offscreen"; type: "retry"; token: string | null; apiUrl: string }
  | { to: "offscreen"; type: "stop"; token: string | null; title: string; meetingType: MeetingType; apiUrl: string }
  | { to: "background"; type: "whoami" }
  | { to: "background"; type: "falantes" }
  /** Nível do áudio (RMS 0 a 1) para o medidor da pílula, no máximo 4 por segundo (#253). */
  | { to: "background"; type: "nivel"; nivel: number }
  | { to: "background"; type: "microfone-padrao" }
  | { to: "background"; type: "email-start"; email: string }
  | { to: "background"; type: "upload-progress"; loaded: number; total: number }
  | { to: "background"; type: "upload-done"; meetingId: string }
  | { to: "background"; type: "upload-error"; error: string; retryable?: boolean; downloadUrl?: string }
  | { to: "background"; type: "upload-delayed"; until: number; attempt: number }
  | { to: "background"; type: "live-on"; meetingId: string }
  | { to: "background"; type: "live-off"; error: string }
  | { to: "background"; type: "sem-som"; semSom: boolean }
  | { to: "background"; type: "selo" };

// Movida para util.ts (#214); continua exportada daqui para quem já importa de types.
export { fmtTime } from "./util";
