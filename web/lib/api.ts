import { demoAdminFeedback, demoAdminInvites, demoAdminMetrics, demoAdminWaitlist } from "./demoAdmin";
import type { EnvioTranscricao } from "./envioTranscricao";
import { DEMO_CODE, demo, demoInviteCheck, demoUser, demoUserFor } from "./demo";
import { demoAudioBlob, demoExtras } from "./demoExtras";
import { demoCheckout, demoPortal, demoSubscription } from "./demoPlan";
import { conexao } from "./conexao";
import { mensagem429 } from "./espera";
import { lerTrecho } from "./trechoBusca";
import { type Pagina, cursorDe, juntarPaginas } from "./paginas";
import { precisaRenovar, travaAtiva } from "./sessao";
import { PLAN_CATALOG } from "./plans";
import { ehIdPublico } from "./idPublico";
import type { AdminFeedback, AdminInvite, AdminMetrics, AdminWaitlist, Answer, AskHistoryItem, AutoJoinRule, BotSession, BotSettings, CalendarConnection, CalendarEvent, CalendarId, CheckoutInput, CoachReport, CoachTrends, CoachWeekly, ExportContent, ExportResult, Integration, IntegrationId, IntegrationTarget, LiveView, McpInfo, McpToken, Me, Meeting, MeetingExport, MeetingInsights, MeetingSource, MeetingSummary, MeetingTeam, MeetingType, Plan, Preferences, PublicShare, PublicTranscript, QueueInfo, Scope, Segment, ShareInfo, Speaker, Status, Subscription, Task, Team, TeamInvite, TeamMember, TrainingConsent, User, Webhook, WebhookDelivery, WebhookEvent } from "./types";

export const BASE = process.env.NEXT_PUBLIC_API_URL?.replace(/\/+$/, "");
export const IS_DEMO = !BASE;

const TOKEN_KEY = "ouvira.token";
const DEMO_USER_KEY = "ouvira.demo.user";
const DEMO_PERGUNTA_KEY = "ouvira:demo-pergunta-feedback";

export class ApiError extends Error {
  status: number;
  /** `code` do corpo de erro, quando a API manda (ex.: INVITE_EXPIRED, INVITE_REQUIRED). */
  code?: string;
  /** Header X-Request-Id da resposta: aparece discreto nas telas de erro, para o suporte achar nos logs. */
  requestId?: string;
  constructor(message: string, status: number, code?: string, requestId?: string) {
    super(message);
    this.status = status;
    this.code = code;
    this.requestId = requestId;
  }
}

function store(): Storage | null {
  try {
    return typeof window === "undefined" ? null : window.localStorage;
  } catch {
    return null;
  }
}
export function getToken(): string | null {
  try {
    return store()?.getItem(TOKEN_KEY) ?? null;
  } catch {
    return null;
  }
}
export function setToken(t: string | null) {
  try {
    if (t) store()?.setItem(TOKEN_KEY, t);
    else store()?.removeItem(TOKEN_KEY);
  } catch {
    /* sem armazenamento: a sessão vale só nesta aba */
  }
}
function readDemoUser(): User {
  try {
    const raw = store()?.getItem(DEMO_USER_KEY);
    if (raw) return JSON.parse(raw) as User;
  } catch {}
  return demoUser;
}
function writeDemoUser(u: User) {
  try {
    store()?.setItem(DEMO_USER_KEY, JSON.stringify(u));
  } catch {}
}

/** Sessão vencida: apaga o token e manda para o login. */
export function expireSession() {
  setToken(null);
  // eslint-disable-next-line @next/next/no-location-assign-relative-destination
  if (typeof window !== "undefined" && !window.location.pathname.startsWith("/entrar")) window.location.href = "/entrar/";
}

const TRAVA_KEY = "ouvira.token.renovando";
let renovando: Promise<void> | null = null;

/**
 * Troca o token por um novo (POST /api/auth/refresh) quando faltam menos de 3 dias para vencer.
 * Uma chamada por vez nesta aba (as outras esperam a mesma) e uma marca no localStorage para outra aba
 * não pedir junto. 401 é sessão encerrada: vai para o login. Qualquer outra falha fica para a próxima
 * conferência (o token atual ainda vale).
 */
export function renovarSessao(): Promise<void> {
  if (IS_DEMO || !precisaRenovar(getToken(), Date.now())) return Promise.resolve();
  if (renovando) return renovando;
  try {
    if (travaAtiva(store()?.getItem(TRAVA_KEY) ?? null, Date.now())) return Promise.resolve();
    store()?.setItem(TRAVA_KEY, String(Date.now()));
  } catch {}
  renovando = (async () => {
    try {
      const r = await req<{ token?: string }>("/api/auth/refresh", { method: "POST" });
      if (r?.token) setToken(r.token);
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) expireSession();
    } finally {
      renovando = null;
      try {
        store()?.removeItem(TRAVA_KEY);
      } catch {}
    }
  })();
  return renovando;
}

// ---- formas cruas da API (dto/ em Java) -> tipos do app
/** Ordem igual a SpeakerPalette.java e a spk-1..6 (app/globals.css). LEGADO: a paleta terracota, para reuniões já salvas. */
const PALETTE = ["#0F766E", "#86198F", "#A16207", "#C2410C", "#4D7C0F", "#BE185D"];
const LEGADO = ["#C2410C", "#0F766E", "#7C3AED", "#B45309", "#2563EB", "#BE185D"];
type RawSpeaker = { label: string; name: string; color: string };
type RawTask = { id: number | string; meetingId: number | string | null; meetingTitle: string; text: string; owner: string | null; due: string | null; done: boolean; startSec: number | null };
type RawUser = { id: number | string; name: string | null; email: string; avatarUrl: string | null; onboarded?: boolean };
const toUser = (u: RawUser): User => ({ id: String(u.id), name: u.name, email: u.email, avatarUrl: u.avatarUrl, onboarded: u.onboarded });
const toSpeaker = (s: RawSpeaker, i: number): Speaker => {
  const cor = s.color?.toUpperCase() ?? "";
  const k = PALETTE.includes(cor) ? PALETTE.indexOf(cor) : LEGADO.indexOf(cor);
  return { label: s.label, name: s.name, color: k >= 0 ? k : i };
};
const toTask = (t: RawTask): Task => ({ id: String(t.id), meetingId: t.meetingId == null ? "" : String(t.meetingId), meetingTitle: t.meetingTitle, text: t.text, owner: t.owner, due: t.due, done: t.done, startSec: t.startSec ?? 0 });
const toQueue = (q: { id?: number | string; queuePosition?: number; etaText?: string }): QueueInfo => ({ id: String(q.id ?? ""), queuePosition: q.queuePosition, etaText: q.etaText });
/** Etapa do pipeline (MeetingPipeline) -> 1..4 das etapas desenhadas. */
export function stepNumber(step: string | null | undefined): number {
  switch (step) {
    case "TRANSCRIBE": return 2;
    case "DIARIZE": case "ALIGN": return 3;
    case "SUMMARIZE": case "SAVE": case "FINALIZE": case "DONE": return 4;
    default: return 1;
  }
}
type RawMeeting = { id: string; title: string; type: MeetingType; status: Status; durationSec: number | null; createdAt: string; speakers: RawSpeaker[]; segments: Segment[]; summary: string | null; decisions: string[]; tasks: RawTask[]; queuePosition?: number | null; etaText?: string | null; errorCode?: string | null; audioAvailable?: boolean; audioExpiresAt?: string | null; playbackAllowed?: boolean; topics?: Meeting["topics"]; openQuestions?: string[]; speakerStats?: Meeting["speakerStats"]; mine?: boolean };
const toMeeting = (m: RawMeeting): Meeting => ({
  id: String(m.id), title: m.title, type: m.type, status: m.status, durationSec: m.durationSec ?? 0, createdAt: m.createdAt,
  speakers: (m.speakers ?? []).map(toSpeaker), segments: m.segments ?? [], summary: m.summary ?? "", decisions: m.decisions ?? [], tasks: (m.tasks ?? []).map(toTask),
  queuePosition: m.queuePosition ?? undefined, etaText: m.etaText ?? undefined, errorCode: m.errorCode || undefined,
  // `mine` vem do detalhe; sem o campo (API antiga), vale como dona.
  mine: m.mine ?? true, audioAvailable: !!m.audioAvailable, audioExpiresAt: m.audioExpiresAt ?? undefined,
  playbackAllowed: !!m.playbackAllowed,
  topics: m.topics ?? [], openQuestions: m.openQuestions ?? [], speakerStats: m.speakerStats ?? [],
});
const id = (v: number | string) => String(v);

/** Formatos aceitos pela API (UploadService.EXTENSIONS) e o MIME que ela espera de cada um. */
export const UPLOAD_MIME: Record<string, string> = { mp3: "audio/mpeg", m4a: "audio/mp4", wav: "audio/wav", webm: "audio/webm", ogg: "audio/ogg", mp4: "video/mp4" };
const API_MIMES = new Set(["audio/mpeg", "audio/mp3", "audio/mp4", "audio/x-m4a", "audio/m4a", "audio/aac", "audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave", "audio/webm", "video/webm", "audio/ogg", "application/ogg", "video/mp4"]);
/** A API recusa MIME vazio ou fora da lista; alguns navegadores mandam vazio (ou `audio/x-m4a`, aceito). */
export function uploadBlob(file: File): Blob {
  const mime = file.type.split(";")[0].trim().toLowerCase();
  if (API_MIMES.has(mime)) return file;
  const ext = file.name.split(".").pop()?.toLowerCase() ?? "";
  return UPLOAD_MIME[ext] ? new Blob([file], { type: UPLOAD_MIME[ext] }) : file;
}

async function req<T>(path: string, init: RequestInit & { json?: unknown } = {}): Promise<T> {
  return (await reqRes<T>(path, init)).data;
}

/** Como req, mas devolve também os cabeçalhos da resposta (ex.: X-Next-Cursor da lista paginada). */
async function reqRes<T>(path: string, init: RequestInit & { json?: unknown } = {}): Promise<{ data: T; headers: Headers }> {
  const headers: Record<string, string> = { ...(init.headers as Record<string, string>) };
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (init.json !== undefined) {
    headers["Content-Type"] = "application/json";
    init.body = JSON.stringify(init.json);
  }
  let res: Response;
  try {
    res = await fetch(`${BASE}${path}`, { ...init, headers });
  } catch {
    // #254: chamada cancelada pela própria tela não é queda de rede.
    if (!init.signal?.aborted) conexao.notificar("falha-rede");
    throw new ApiError("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0);
  }
  conexao.notificar("sucesso"); // qualquer resposta, até um erro, mostra que o servidor está ao alcance
  if (!res.ok) {
    const body = await res.json().catch(() => null);
    if (res.status === 401 && !path.startsWith("/api/auth/")) expireSession();
    const rid = res.headers.get("X-Request-Id") ?? undefined;
    const msg = res.status === 429 ? mensagem429(body?.message, res.headers.get("Retry-After")) : (body?.message ?? "Não deu certo. Tente de novo em instantes.");
    throw new ApiError(msg, res.status, body?.code ?? body?.errorCode ?? undefined, rid);
  }
  if (res.status === 204) return { data: undefined as T, headers: res.headers };
  return { data: (await res.json()) as T, headers: res.headers };
}

/** Upload multipart com progresso real (fetch ainda não expõe progresso de envio). */
function uploadXhr(file: File, title: string, type: MeetingType, onProgress?: (f: number) => void): Promise<QueueInfo> {
  return new Promise((resolve, reject) => {
    const f = new FormData();
    f.append("file", uploadBlob(file), file.name);
    f.append("title", title);
    f.append("type", type);
    f.append("source", "upload");
    const xhr = new XMLHttpRequest();
    xhr.open("POST", `${BASE}/api/meetings`);
    const token = getToken();
    if (token) xhr.setRequestHeader("Authorization", `Bearer ${token}`);
    xhr.upload.onprogress = (e) => e.lengthComputable && onProgress?.(e.loaded / e.total);
    xhr.onerror = () => reject(new ApiError("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0));
    xhr.onload = () => {
      let body: { message?: string } | null = null;
      try { body = JSON.parse(xhr.responseText); } catch {}
      if (xhr.status >= 200 && xhr.status < 300) return resolve(toQueue((body ?? {}) as { id?: number }));
      if (xhr.status === 401) expireSession();
      const fallback = xhr.status === 413 ? "O arquivo passa do limite de 500 MB." : "Não deu certo. Tente de novo em instantes.";
      const msg = body?.message ?? fallback;
      // 429 do envio: com Retry-After diz quanto esperar; sem ele, fica como antes (a mensagem da API).
      reject(new ApiError(xhr.status === 429 ? mensagem429(body?.message, xhr.getResponseHeader("Retry-After"), msg) : msg, xhr.status));
    };
    xhr.send(f);
  });
}

const wait = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));
type RawAdminInvite = Omit<AdminInvite, "id" | "link"> & { id: number; link?: string | null };
const adminInvite = (i: RawAdminInvite): AdminInvite => ({ ...i, id: String(i.id), link: i.link ?? null });

const INVITE_MSG: Record<string, string> = {
  INVITE_INVALID: "Este convite não é válido. Confira o link do e-mail.",
  INVITE_EXPIRED: "Este convite expirou.",
  INVITE_ALREADY_USED: "Este convite já foi usado.",
  INVITE_EMAIL_MISMATCH: "Este convite foi enviado para outro e-mail.",
  INVITE_REQUIRED: "A Ouvira está em beta fechado. Se você estiver na lista, vai receber o convite por e-mail.",
};
/** Demo: o "servidor" confere o convite no login, como a API. */
function demoInvite(inviteCode: string | undefined, email: string | null) {
  const code = demoInviteCheck(inviteCode, email);
  if (code) throw new ApiError(INVITE_MSG[code], 403, code, "demo-req-0001");
}

type RawCalendarEvent = Omit<CalendarEvent, "id" | "sessionId" | "meetingId" | "seriesId" | "seriesAutoJoin"> & {
  id: number | string; sessionId: number | string | null; meetingId: number | string | null;
  /** Só vêm da API com a série (#422); antes disso, a reunião aparece sozinha. */
  seriesId?: string | null; seriesAutoJoin?: boolean | null;
};
const toCalendarEvent = (e: RawCalendarEvent): CalendarEvent => ({
  ...e, id: id(e.id), sessionId: e.sessionId == null ? null : id(e.sessionId), meetingId: e.meetingId == null ? null : id(e.meetingId),
  seriesId: e.seriesId ?? null, seriesAutoJoin: e.seriesAutoJoin ?? null,
});
type RawBotSession = Omit<BotSession, "id" | "meetingId"> & { id: number | string; meetingId: number | string | null };
const toBotSession = (b: RawBotSession): BotSession => ({ ...b, id: id(b.id), meetingId: b.meetingId == null ? null : id(b.meetingId) });

/** Tamanho da página no modo demonstração (a API usa 50 por padrão). */
const PAGINA_REUNIOES = 50;

/** Refazer resumo: `running` enquanto a IA resume; `failed` quando a última tentativa falhou de novo. */
export type SummaryRetry = { running: boolean; failed: boolean };

export const api = {
  // ---- autenticação
  async loginGoogle(idToken: string, inviteCode?: string): Promise<User> {
    if (IS_DEMO) {
      await wait(600);
      demoInvite(inviteCode, null);
      setToken("demo-token");
      writeDemoUser(demoUser);
      return demoUser;
    }
    const r = await req<{ token: string; user: RawUser }>("/api/auth/google", { method: "POST", json: { idToken, ...(inviteCode ? { inviteCode } : {}) } });
    setToken(r.token);
    return toUser(r.user);
  },
  async emailStart(email: string, turnstileToken: string, inviteCode?: string): Promise<void> {
    if (IS_DEMO) {
      await wait(700);
      demoInvite(inviteCode, email);
      return;
    }
    await req<void>("/api/auth/email/start", { method: "POST", json: { email, turnstileToken, ...(inviteCode ? { inviteCode } : {}) } });
  },
  async emailVerify(email: string, code: string, inviteCode?: string): Promise<User> {
    if (IS_DEMO) {
      await wait(600);
      if (code !== DEMO_CODE) throw new ApiError("Código inválido ou expirado. Confira os 6 dígitos ou peça um novo.", 400);
      demoInvite(inviteCode, email);
      const u = demoUserFor(email);
      setToken("demo-token");
      writeDemoUser(u);
      return u;
    }
    const r = await req<{ token: string; user: RawUser }>("/api/auth/email/verify", { method: "POST", json: { email, code, ...(inviteCode ? { inviteCode } : {}) } });
    setToken(r.token);
    return toUser(r.user);
  },
  async me(): Promise<Me> {
    if (IS_DEMO) {
      if (!getToken()) throw new ApiError("Sessão expirada.", 401);
      return { ...(await demo.me(readDemoUser())), feedbackPrompt: !store()?.getItem(DEMO_PERGUNTA_KEY) };
    }
    const r = await req<RawUser & { usage: Me["usage"]; notifyEmail?: boolean; admin?: boolean; feedbackPrompt?: boolean }>("/api/me");
    return { ...toUser(r), usage: r.usage, notifyEmail: r.notifyEmail, admin: r.admin === true, feedbackPrompt: r.feedbackPrompt === true };
  },
  /** POST /api/me/onboarding: fim das boas-vindas; o app para de abri-las depois do login. */
  async completeOnboarding(): Promise<void> {
    if (IS_DEMO) return writeDemoUser({ ...readDemoUser(), onboarded: true });
    await req<void>("/api/me/onboarding", { method: "POST" });
  },
  async updateName(name: string): Promise<void> {
    if (IS_DEMO) return writeDemoUser({ ...readDemoUser(), name });
    await req<void>("/api/me", { method: "PATCH", json: { name } });
  },
  /** GET /api/me/preferences. */
  async getPreferences(): Promise<Preferences> {
    if (IS_DEMO) return demoExtras.getPreferences();
    return req<Preferences>("/api/me/preferences");
  },
  /** PUT /api/me/preferences: manda só o campo que mudou (os ausentes ficam como estão). */
  async setPreferences(p: Partial<Preferences>): Promise<Preferences> {
    if (IS_DEMO) return demoExtras.setPreferences(p);
    return req<Preferences>("/api/me/preferences", { method: "PUT", json: p });
  },
  /** GET /api/me/training-consent. `currentVersion` é a versão do texto que a tela mostra. */
  async getTrainingConsent(): Promise<TrainingConsent> {
    if (IS_DEMO) return demoExtras.getConsent();
    return req<TrainingConsent>("/api/me/training-consent");
  },
  /** PUT /api/me/training-consent. Aceitar manda `version = currentVersion`; revogar manda só `accepted: false`. */
  async setTrainingConsent(accepted: boolean, currentVersion: string): Promise<TrainingConsent> {
    if (IS_DEMO) return demoExtras.setConsent(accepted);
    return req<TrainingConsent>("/api/me/training-consent", { method: "PUT", json: accepted ? { accepted, version: currentVersion } : { accepted } });
  },
  async logout(): Promise<void> {
    if (!IS_DEMO) await req<void>("/api/auth/logout", { method: "POST" }).catch(() => {});
    setToken(null);
  },
  /** POST /api/me/logout-all: encerra todas as sessões, inclusive esta. Só apaga o token local se a API confirmar. */
  async logoutAll(): Promise<void> {
    if (IS_DEMO) await wait(700);
    else await req<void>("/api/me/logout-all", { method: "POST" });
    setToken(null);
  },
  async deleteAccount(): Promise<void> {
    if (IS_DEMO) await wait(700);
    else await req<void>("/api/me", { method: "DELETE" });
    setToken(null);
  },

  // ---- beta fechado (atrás de FEATURES.invites / FEATURES.feedback)
  /** POST /api/feedback { text? (até 2000), rating? 1-5 (um dos dois), meetingId?, context? (até 100) } -> 201. 429 acima de 10/min. */
  async sendFeedback(f: { rating: number | null; text: string; meetingId?: string; context: string }): Promise<void> {
    if (IS_DEMO) {
      await wait(900);
      if (/erro/i.test(f.text)) throw new ApiError("Não conseguimos enviar agora.", 503, undefined, "demo-req-0002");
      store()?.setItem(DEMO_PERGUNTA_KEY, "1");
      return;
    }
    const body = { ...(f.text ? { text: f.text.slice(0, 2000) } : {}), context: f.context.slice(0, 100), ...(f.rating ? { rating: f.rating } : {}), ...(f.meetingId && !f.meetingId.startsWith("demo") ? { meetingId: f.meetingId } : {}) };
    await req<void>("/api/feedback", { method: "POST", json: body });
  },

  /** GET /api/feedback: os feedbacks que a própria pessoa enviou (para "Exportar meus dados"). */
  async myFeedback(): Promise<{ rating: number | null; text: string | null; context: string | null; createdAt: string }[]> {
    if (IS_DEMO) return [];
    return req("/api/feedback");
  },

  /** POST /api/feedback/prompt: verdadeiro uma única vez por pessoa, e nunca para quem já mandou feedback. */
  async claimFeedbackPrompt(): Promise<boolean> {
    if (IS_DEMO) {
      if (store()?.getItem(DEMO_PERGUNTA_KEY)) return false;
      store()?.setItem(DEMO_PERGUNTA_KEY, "1");
      return true;
    }
    return (await req<{ show: boolean }>("/api/feedback/prompt", { method: "POST" })).show;
  },

  /** GET /api/admin/feedback?limit=: mais novos primeiro. 404 para quem não é admin. */
  async adminFeedback(limit: number): Promise<AdminFeedback[]> {
    if (IS_DEMO) return demoAdminFeedback().slice(0, limit);
    return req<AdminFeedback[]>(`/api/admin/feedback?limit=${limit}`);
  },

  /** GET /api/admin/metrics?days=: métricas do beta. 404 para quem não é admin. */
  async adminMetrics(days: number): Promise<AdminMetrics> {
    if (IS_DEMO) return demoAdminMetrics(days);
    return req<AdminMetrics>(`/api/admin/metrics?days=${days}`);
  },

  /** GET /api/admin/waitlist?limit=&offset=: e-mails da lista de espera, mais recentes primeiro. 404 para quem não é admin. */
  async adminWaitlist(limit: number, offset: number): Promise<AdminWaitlist> {
    if (IS_DEMO) return demoAdminWaitlist(limit, offset);
    return req<AdminWaitlist>(`/api/admin/waitlist?limit=${limit}&offset=${offset}`);
  },

  // ---- convites do beta (admin)
  /** GET /api/admin/invites: mais novos primeiro. */
  async adminInvites(): Promise<AdminInvite[]> {
    if (IS_DEMO) return demoAdminInvites.list();
    return (await req<RawAdminInvite[]>("/api/admin/invites")).map(adminInvite);
  },
  /** GET /api/admin/invites/queue: quantas pessoas da lista de espera ainda não têm convite nem conta. */
  async adminInviteQueue(): Promise<number> {
    if (IS_DEMO) return demoAdminInvites.queue();
    return (await req<{ waiting: number }>("/api/admin/invites/queue")).waiting;
  },
  /** POST /api/admin/invites { count }: convida as próximas N da lista de espera (cada uma vem com `link`). */
  async adminInviteNext(count: number): Promise<AdminInvite[]> {
    if (IS_DEMO) return demoAdminInvites.next(count);
    return (await req<{ invited: RawAdminInvite[] }>("/api/admin/invites", { method: "POST", json: { count } })).invited.map(adminInvite);
  },
  /** POST /api/admin/invites/email { email }: convida um e-mail específico (devolve `link`). */
  async adminInviteEmail(email: string): Promise<AdminInvite> {
    if (IS_DEMO) return demoAdminInvites.email(email);
    return adminInvite(await req<RawAdminInvite>("/api/admin/invites/email", { method: "POST", json: { email } }));
  },
  /** POST /api/admin/invites/{id}/resend: código novo (o anterior deixa de valer) e `link`. */
  async adminResendInvite(inviteId: string): Promise<AdminInvite> {
    if (IS_DEMO) return demoAdminInvites.resend(inviteId);
    return adminInvite(await req<RawAdminInvite>(`/api/admin/invites/${encodeURIComponent(inviteId)}/resend`, { method: "POST" }));
  },
  /** POST /api/admin/invites/{id}/revoke. */
  async adminRevokeInvite(inviteId: string): Promise<AdminInvite> {
    if (IS_DEMO) return demoAdminInvites.revoke(inviteId);
    return adminInvite(await req<RawAdminInvite>(`/api/admin/invites/${encodeURIComponent(inviteId)}/revoke`, { method: "POST" }));
  },

  // ---- reuniões
  /** Primeira página da lista (as 50 mais novas). Para ir além, use listMeetingsPage ou listAllMeetings. */
  async listMeetings(q = "", status: Status | "" = "", scope: Scope = "minhas"): Promise<MeetingSummary[]> {
    return (await api.listMeetingsPage(q, status, scope)).items;
  },
  /**
   * GET /api/meetings paginada: mais novas primeiro, 50 por página. `before` é o cursor que veio no
   * cabeçalho X-Next-Cursor da página anterior; `next` volta null quando acabou.
   */
  async listMeetingsPage(q = "", status: Status | "" = "", scope: Scope = "minhas", before?: string): Promise<Pagina<MeetingSummary>> {
    if (IS_DEMO) {
      const all = await demo.list(q, status, scope);
      const start = before ? all.findIndex((m) => m.id === before) + 1 : 0;
      const items = all.slice(start, start + PAGINA_REUNIOES);
      return { items, next: start + PAGINA_REUNIOES < all.length ? items[items.length - 1].id : null };
    }
    const p = new URLSearchParams({ q, status });
    if (scope !== "minhas") p.set("scope", scope);
    if (before) p.set("before", before);
    const { data: r, headers } = await reqRes<{ id: string; title: string; type: MeetingType; durationSec: number | null; createdAt: string; status: Status; speakers: RawSpeaker[]; mine?: boolean; ownerName?: string | null; source?: MeetingSource; snippet?: string | null }[]>(`/api/meetings?${p}`);
    return {
      items: r.map((m) => ({ id: id(m.id), title: m.title, type: m.type, durationSec: m.durationSec ?? 0, createdAt: m.createdAt, status: m.status, speakers: m.speakers?.length ?? 0, mine: m.mine, ownerName: m.ownerName, source: m.source, snippet: lerTrecho(m.snippet) })),
      next: cursorDe(headers.get("X-Next-Cursor")),
    };
  },
  /** Todas as reuniões da pessoa, seguindo as páginas até o fim (usado no "Exportar meus dados"). */
  async listAllMeetings(): Promise<MeetingSummary[]> {
    let page = await api.listMeetingsPage();
    let all = page.items;
    for (let i = 0; page.next && i < 200; i++) {
      page = await api.listMeetingsPage("", "", "minhas", page.next);
      all = juntarPaginas(all, all.concat(page.items));
    }
    return all;
  },
  async getMeeting(id: string): Promise<Meeting | null> {
    if (IS_DEMO) return demo.get(id);
    // A API só aceita o UUID público nas rotas (#161); outro valor nem vai para a rede.
    if (!ehIdPublico(id)) return null;
    try {
      return toMeeting(await req<RawMeeting>(`/api/meetings/${encodeURIComponent(id)}`));
    } catch (e) {
      if (e instanceof ApiError && e.status === 404) return null;
      throw e;
    }
  },
  async createMeeting(file: File, title: string, type: MeetingType, durationSec: number, onProgress?: (fraction: number) => void): Promise<QueueInfo> {
    if (IS_DEMO) return demo.create(file, title, type, durationSec);
    return uploadXhr(file, title, type, onProgress);
  },
  async patchMeeting(id: string, p: { title?: string; summary?: string; speakers?: Speaker[] }): Promise<Meeting | null> {
    if (IS_DEMO) return demo.patch(id, p);
    const body = { title: p.title, summary: p.summary, speakers: p.speakers?.map((x) => ({ label: x.label, name: x.name })) };
    return toMeeting(await req<RawMeeting>(`/api/meetings/${encodeURIComponent(id)}`, { method: "PATCH", json: body }));
  },
  async deleteMeeting(id: string): Promise<void> {
    if (IS_DEMO) return demo.remove(id);
    await req<void>(`/api/meetings/${encodeURIComponent(id)}`, { method: "DELETE" });
  },
  /** GET /api/meetings/{id}/audio com Authorization (a tag <audio> não manda o header): devolve um blob: URL, que aceita seek. */
  async audioUrl(meetingId: string, durationSec = 0): Promise<string> {
    if (IS_DEMO) return URL.createObjectURL(demoAudioBlob(durationSec));
    const headers: Record<string, string> = {};
    const token = getToken();
    if (token) headers.Authorization = `Bearer ${token}`;
    let res: Response;
    try {
      res = await fetch(`${BASE}/api/meetings/${encodeURIComponent(meetingId)}/audio`, { headers });
    } catch {
      throw new ApiError("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0);
    }
    if (res.status === 401) expireSession();
    if (res.status === 402) throw new ApiError("Ouvir de novo é do plano Pro.", 402, "PLAN_REQUIRED");
    if (!res.ok) throw new ApiError(res.status === 404 ? "O áudio desta reunião não está mais disponível." : "Não foi possível carregar o áudio.", res.status);
    return URL.createObjectURL(await res.blob());
  },
  /** DELETE /api/meetings/{id}/audio: apaga só o áudio; a transcrição fica. */
  async deleteAudio(meetingId: string): Promise<void> {
    if (IS_DEMO) return demo.deleteAudio(meetingId);
    await req<void>(`/api/meetings/${encodeURIComponent(meetingId)}/audio`, { method: "DELETE" });
  },
  /** GET /api/meetings/{id}/coach: só a dona e só com a reunião pronta (404 e 409 nos demais casos). */
  async getCoach(meetingId: string): Promise<CoachReport> {
    if (IS_DEMO) return demoExtras.coach(meetingId);
    const r = await req<Omit<CoachReport, "meetingId"> & { meetingId: number }>(`/api/meetings/${encodeURIComponent(meetingId)}/coach`);
    return { ...r, meetingId: id(r.meetingId) };
  },
  /** GET /api/me/coach/trends. */
  async coachTrends(): Promise<CoachTrends> {
    if (IS_DEMO) return demoExtras.coachTrends();
    const r = await req<Omit<CoachTrends, "meetings"> & { meetings: (Omit<CoachTrends["meetings"][number], "meetingId"> & { meetingId: number })[] }>("/api/me/coach/trends");
    return { ...r, meetings: r.meetings.map((m) => ({ ...m, meetingId: id(m.meetingId) })) };
  },

  // ---- planos e cobrança
  /** GET /api/plans (público): catálogo com preços em centavos. */
  async plans(): Promise<Plan[]> {
    if (IS_DEMO) return PLAN_CATALOG;
    return req<Plan[]>("/api/plans");
  },
  /** GET /api/me/subscription: plano em vigor, licenças, uso do mês e aviso do áudio. */
  async subscription(): Promise<Subscription> {
    if (IS_DEMO) return demoSubscription();
    const r = await req<Omit<Subscription, "teamId"> & { teamId: number | string | null }>("/api/me/subscription");
    return { ...r, teamId: r.teamId == null ? null : id(r.teamId) };
  },
  /** GET /api/billing/status: se dá para assinar agora. No beta sem Stripe vem fechado, com o aviso. */
  async billingStatus(): Promise<{ checkoutOpen: boolean; message: string | null }> {
    if (IS_DEMO) return { checkoutOpen: true, message: null };
    return req<{ checkoutOpen: boolean; message: string | null }>("/api/billing/status");
  },
  /** POST /api/billing/checkout: devolve o endereço do pagamento (Stripe). No demo ativa o plano na hora. */
  async checkout(input: CheckoutInput): Promise<string> {
    if (IS_DEMO) {
      await wait(500);
      demoCheckout(input);
      return "/app/planos/?assinatura=ok";
    }
    const r = await req<{ url: string }>("/api/billing/checkout", { method: "POST", json: { plan: input.plan, interval: input.interval, seats: input.seats, teamId: input.teamId || undefined } });
    return r.url;
  },
  /** POST /api/billing/portal: endereço do portal do cliente (trocar cartão, cancelar, faturas). */
  async billingPortal(): Promise<string> {
    if (IS_DEMO) {
      await wait(400);
      demoPortal();
      return "/app/planos/";
    }
    return (await req<{ url: string }>("/api/billing/portal", { method: "POST" })).url;
  },
  /** GET /api/meetings/{id}/engajamento: dona e membros de equipe (cada um vê o que a regra de privacidade permite). */
  async getInsights(meetingId: string): Promise<MeetingInsights> {
    if (IS_DEMO) return demoExtras.insights(meetingId);
    const r = await req<Omit<MeetingInsights, "meetingId"> & { meetingId: number }>(`/api/meetings/${encodeURIComponent(meetingId)}/engajamento`);
    return { ...r, meetingId: id(r.meetingId) };
  },
  /** GET /api/me/coach/trends/semanal?semanas=N (1 a 52): Coaching Trends. */
  async coachWeekly(weeks: number): Promise<CoachWeekly> {
    if (IS_DEMO) return demoExtras.coachWeekly(weeks);
    return req<CoachWeekly>(`/api/me/coach/trends/semanal?semanas=${weeks}`);
  },

  // ---- integrações (Notion, Trello, Slack)
  /** GET /api/integrations. */
  async integrations(): Promise<Integration[]> {
    if (IS_DEMO) return demoExtras.integrations();
    return req<Integration[]>("/api/integrations");
  },
  /**
   * GET /api/integrations/{tipo}/connect -> { url }; o app leva a pessoa até lá e ela volta em /app/integracoes.
   * No demo conecta na hora e devolve `null` (sem sair do app).
   */
  async connectIntegration(tipo: IntegrationId): Promise<string | null> {
    if (IS_DEMO) {
      await demoExtras.connect(tipo);
      return null;
    }
    return (await req<{ url: string }>(`/api/integrations/${tipo}/connect`)).url;
  },
  /** POST /api/integrations/trello/token { token }: o token vem do fragmento (#token=) da URL de retorno. */
  async sendTrelloToken(token: string): Promise<Integration[]> {
    if (IS_DEMO) return demoExtras.connect("trello");
    return req<Integration[]>("/api/integrations/trello/token", { method: "POST", json: { token } });
  },
  /** DELETE /api/integrations/{tipo} (idempotente). */
  async disconnectIntegration(tipo: IntegrationId): Promise<void> {
    if (IS_DEMO) return demoExtras.disconnect(tipo);
    await req<void>(`/api/integrations/${tipo}`, { method: "DELETE" });
  },
  /** GET /api/integrations/{tipo}/targets: databases do Notion, listas do Trello ou canais do Slack. */
  async integrationTargets(tipo: IntegrationId): Promise<IntegrationTarget[]> {
    if (IS_DEMO) return demoExtras.targets(tipo);
    return req<IntegrationTarget[]>(`/api/integrations/${tipo}/targets`);
  },
  /**
   * POST /api/meetings/{id}/export { tipo, targetId, conteudo, reenviar }. Sem `reenviar`, um envio igual a um já feito
   * (mesmo serviço, conteúdo e destino) volta 409 com o código EXPORT_ALREADY_SENT. `tasksOpen` só serve ao demo.
   */
  async sendTo(meetingId: string, tipo: IntegrationId, targetId: string, conteudo: ExportContent, tasksOpen = 0, reenviar = false): Promise<ExportResult> {
    if (IS_DEMO) return demoExtras.export(meetingId, tipo, conteudo, tasksOpen);
    return req<ExportResult>(`/api/meetings/${encodeURIComponent(meetingId)}/export`, { method: "POST", json: { tipo, targetId, conteudo, reenviar } });
  },
  /** GET /api/meetings/{id}/exports: envios que deram certo, do mais novo ao mais antigo. */
  async meetingExports(meetingId: string): Promise<MeetingExport[]> {
    if (IS_DEMO) return demoExtras.exports(meetingId);
    return req<MeetingExport[]>(`/api/meetings/${encodeURIComponent(meetingId)}/exports`);
  },

  // ---- webhooks de saída e servidor MCP (Integrações)
  /** GET /api/webhooks. */
  async webhooks(): Promise<Webhook[]> {
    if (IS_DEMO) return demoExtras.webhooks();
    return (await req<(Omit<Webhook, "id"> & { id: number | string })[]>("/api/webhooks")).map((w) => ({ ...w, id: id(w.id) }));
  },
  /** POST /api/webhooks { url, events }. O `secret` volta só aqui. */
  async createWebhook(url: string, events: WebhookEvent[]): Promise<Webhook> {
    if (IS_DEMO) return demoExtras.createWebhook(url, events);
    const w = await req<Omit<Webhook, "id"> & { id: number | string }>("/api/webhooks", { method: "POST", json: { url, events } });
    return { ...w, id: id(w.id) };
  },
  /** PATCH /api/webhooks/{id}: `active: true` reativa e zera as falhas. */
  async updateWebhook(webhookId: string, p: { url?: string; events?: WebhookEvent[]; active?: boolean }): Promise<Webhook> {
    if (IS_DEMO) return demoExtras.updateWebhook(webhookId, p);
    const w = await req<Omit<Webhook, "id"> & { id: number | string }>(`/api/webhooks/${encodeURIComponent(webhookId)}`, { method: "PATCH", json: p });
    return { ...w, id: id(w.id) };
  },
  /** DELETE /api/webhooks/{id}. */
  async deleteWebhook(webhookId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.deleteWebhook(webhookId);
    await req<void>(`/api/webhooks/${encodeURIComponent(webhookId)}`, { method: "DELETE" });
  },
  /** POST /api/webhooks/{id}/test: enfileira um evento de teste; o resultado aparece nas entregas. */
  async testWebhook(webhookId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.testWebhook(webhookId);
    await req<unknown>(`/api/webhooks/${encodeURIComponent(webhookId)}/test`, { method: "POST" });
  },
  /** GET /api/webhooks/{id}/deliveries: as 50 últimas. */
  async webhookDeliveries(webhookId: string): Promise<WebhookDelivery[]> {
    if (IS_DEMO) return demoExtras.deliveries(webhookId);
    return (await req<(Omit<WebhookDelivery, "id"> & { id: number | string })[]>(`/api/webhooks/${encodeURIComponent(webhookId)}/deliveries`)).map((d) => ({ ...d, id: id(d.id) }));
  },
  /** POST /api/webhooks/{id}/deliveries/{deliveryId}/retry: reenvia uma entrega que falhou (vira uma entrega nova na fila). */
  async retryWebhookDelivery(webhookId: string, deliveryId: string): Promise<WebhookDelivery> {
    if (IS_DEMO) return demoExtras.retryDelivery(webhookId, deliveryId);
    const d = await req<Omit<WebhookDelivery, "id"> & { id: number | string }>(
      `/api/webhooks/${encodeURIComponent(webhookId)}/deliveries/${encodeURIComponent(deliveryId)}/retry`, { method: "POST" });
    return { ...d, id: id(d.id) };
  },
  /** GET /api/mcp: URL do servidor MCP e tokens ativos. */
  async mcpInfo(): Promise<McpInfo> {
    if (IS_DEMO) return demoExtras.mcpInfo();
    const r = await req<{ serverUrl: string; tokens: (Omit<McpToken, "id"> & { id: number | string })[] }>("/api/mcp");
    return { ...r, tokens: r.tokens.map((t) => ({ ...t, id: id(t.id) })) };
  },
  /** POST /api/mcp/tokens { name }. O `token` volta só aqui. */
  async createMcpToken(name: string): Promise<McpToken> {
    if (IS_DEMO) return demoExtras.createMcpToken(name);
    const t = await req<Omit<McpToken, "id"> & { id: number | string }>("/api/mcp/tokens", { method: "POST", json: { name } });
    return { ...t, id: id(t.id) };
  },
  /** DELETE /api/mcp/tokens/{id}. */
  async revokeMcpToken(tokenId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.revokeMcpToken(tokenId);
    await req<void>(`/api/mcp/tokens/${encodeURIComponent(tokenId)}`, { method: "DELETE" });
  },
  // ---- agenda e robô (Ouvira Notetaker)
  /** GET /api/calendar/connections: Google, Outlook (e a agenda de demonstração, se o servidor a liga). */
  async calendarConnections(): Promise<CalendarConnection[]> {
    if (IS_DEMO) return demoExtras.calendarConnections();
    return req<CalendarConnection[]>("/api/calendar/connections");
  },
  /** GET /api/calendar/{tipo}/connect -> { url }. No demo conecta na hora e devolve `null`. */
  async connectCalendar(tipo: CalendarId): Promise<string | null> {
    if (IS_DEMO) {
      await demoExtras.connectCalendar(tipo);
      return null;
    }
    return (await req<{ url: string }>(`/api/calendar/${tipo}/connect`)).url;
  },
  /** DELETE /api/calendar/{tipo}. */
  async disconnectCalendar(tipo: CalendarId): Promise<void> {
    if (IS_DEMO) return demoExtras.disconnectCalendar(tipo);
    await req<void>(`/api/calendar/${tipo}`, { method: "DELETE" });
  },
  /** POST /api/calendar/sync: busca a agenda agora e devolve as próximas reuniões. */
  async syncCalendar(): Promise<CalendarEvent[]> {
    if (IS_DEMO) return demoExtras.calendarEvents();
    return (await req<RawCalendarEvent[]>("/api/calendar/sync", { method: "POST" })).map(toCalendarEvent);
  },
  /** GET /api/calendar/events: próximas reuniões com link e o estado do robô. */
  async calendarEvents(): Promise<CalendarEvent[]> {
    if (IS_DEMO) return demoExtras.calendarEvents();
    return (await req<RawCalendarEvent[]>("/api/calendar/events")).map(toCalendarEvent);
  },
  /** PATCH /api/calendar/events/{id} { autoJoin }: true entra, false não entra, null volta a valer a regra. */
  async setEventAutoJoin(eventId: string, autoJoin: boolean | null): Promise<CalendarEvent> {
    if (IS_DEMO) return demoExtras.setEventAutoJoin(eventId, autoJoin);
    return toCalendarEvent(await req<RawCalendarEvent>(`/api/calendar/events/${encodeURIComponent(eventId)}`, { method: "PATCH", json: { autoJoin } }));
  },
  /** PUT /api/calendar/events/{id}/bot-invite { invited } (#472): põe ou tira o robô dos convidados, sem avisar ninguém. */
  async setEventBotInvite(eventId: string, invited: boolean): Promise<CalendarEvent> {
    if (IS_DEMO) return demoExtras.setEventBotInvite(eventId, invited);
    return toCalendarEvent(await req<RawCalendarEvent>(`/api/calendar/events/${encodeURIComponent(eventId)}/bot-invite`, { method: "PUT", json: { invited } }));
  },
  /** PATCH /api/calendar/events/{id}/series { autoJoin } (#422): a escolha vale para todas as datas da série, inclusive as que vão chegar. */
  async setSeriesAutoJoin(eventId: string, autoJoin: boolean | null): Promise<CalendarEvent> {
    if (IS_DEMO) return demoExtras.setSeriesAutoJoin(eventId, autoJoin);
    return toCalendarEvent(await req<RawCalendarEvent>(`/api/calendar/events/${encodeURIComponent(eventId)}/series`, { method: "PATCH", json: { autoJoin } }));
  },
  /** GET /api/bot/settings. */
  async botSettings(): Promise<BotSettings> {
    if (IS_DEMO) return demoExtras.botSettings();
    return req<BotSettings>("/api/bot/settings");
  },
  /** PUT /api/bot/settings { rule }. */
  async saveBotRule(rule: AutoJoinRule): Promise<BotSettings> {
    if (IS_DEMO) return demoExtras.saveBotRule(rule);
    return req<BotSettings>("/api/bot/settings", { method: "PUT", json: { rule } });
  },
  /**
   * POST /api/bot/join { meetingUrl, participantEmails? }: "Enviar robô agora".
   * participantEmails (#317) é opcional: só vai na requisição quando a pessoa digitou algum e-mail.
   */
  async joinBot(meetingUrl: string, participantEmails: string[] = []): Promise<BotSession> {
    if (IS_DEMO) return demoExtras.joinBot(meetingUrl, participantEmails);
    const json = participantEmails.length ? { meetingUrl, participantEmails } : { meetingUrl };
    return toBotSession(await req<RawBotSession>("/api/bot/join", { method: "POST", json }));
  },
  /** GET /api/bot/sessions: robôs recentes e em andamento. */
  async botSessions(): Promise<BotSession[]> {
    if (IS_DEMO) return demoExtras.botSessions();
    return (await req<RawBotSession[]>("/api/bot/sessions")).map(toBotSession);
  },
  /** DELETE /api/bot/sessions/{id}: tira o robô da reunião. */
  async cancelBotSession(sessionId: string): Promise<BotSession> {
    if (IS_DEMO) return demoExtras.cancelBotSession(sessionId);
    return toBotSession(await req<RawBotSession>(`/api/bot/sessions/${encodeURIComponent(sessionId)}`, { method: "DELETE" }));
  },

  // ---- equipes
  async listTeams(): Promise<Team[]> {
    if (IS_DEMO) return demoExtras.teams();
    return (await req<(Omit<Team, "id"> & { id: number | string })[]>("/api/teams")).map((t) => ({ ...t, id: id(t.id) }));
  },
  async createTeam(name: string): Promise<Team> {
    if (IS_DEMO) return demoExtras.createTeam(name);
    const t = await req<Omit<Team, "id"> & { id: number | string }>("/api/teams", { method: "POST", json: { name } });
    return { ...t, id: id(t.id) };
  },
  async deleteTeam(teamId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.deleteTeam(teamId);
    await req<void>(`/api/teams/${encodeURIComponent(teamId)}`, { method: "DELETE" });
  },
  async teamMembers(teamId: string): Promise<TeamMember[]> {
    if (IS_DEMO) return demoExtras.members(teamId);
    return (await req<(Omit<TeamMember, "userId"> & { userId: number | string })[]>(`/api/teams/${encodeURIComponent(teamId)}/members`)).map((m) => ({ ...m, userId: id(m.userId) }));
  },
  /** DELETE /api/teams/{id}/members/{userId}: sair da equipe (o próprio id) ou remover alguém (só o dono). */
  async removeTeamMember(teamId: string, userId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.leaveTeam(teamId);
    await req<void>(`/api/teams/${encodeURIComponent(teamId)}/members/${encodeURIComponent(userId)}`, { method: "DELETE" });
  },
  /** POST /api/teams/{id}/invites { email } (só o dono; 409 se já é membro ou já há convite). */
  async inviteToTeam(teamId: string, email: string): Promise<void> {
    if (IS_DEMO) {
      if (/duplicado/i.test(email)) throw new ApiError("Já existe um convite pendente para esse e-mail.", 409);
      return demoExtras.inviteToTeam(teamId, email);
    }
    await req<unknown>(`/api/teams/${encodeURIComponent(teamId)}/invites`, { method: "POST", json: { email } });
  },
  /** PATCH /api/teams/{id} { name } (só o dono). */
  async renameTeam(teamId: string, name: string): Promise<Team> {
    if (IS_DEMO) return demoExtras.renameTeam(teamId, name);
    const t = await req<Omit<Team, "id"> & { id: number | string }>(`/api/teams/${encodeURIComponent(teamId)}`, { method: "PATCH", json: { name } });
    return { ...t, id: id(t.id) };
  },
  /** GET /api/teams/{id}/invites: convites pendentes da equipe (só o dono). */
  async teamPendingInvites(teamId: string): Promise<TeamInvite[]> {
    if (IS_DEMO) return demoExtras.teamInvites(teamId);
    return (await req<(Omit<TeamInvite, "id" | "teamId"> & { id: number | string; teamId: number | string })[]>(`/api/teams/${encodeURIComponent(teamId)}/invites`)).map((i) => ({ ...i, id: id(i.id), teamId: id(i.teamId) }));
  },
  /** DELETE /api/teams/{id}/invites/{inviteId} (só o dono). */
  async cancelTeamInvite(teamId: string, inviteId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.cancelTeamInvite(teamId, inviteId);
    await req<void>(`/api/teams/${encodeURIComponent(teamId)}/invites/${encodeURIComponent(inviteId)}`, { method: "DELETE" });
  },
  /** GET /api/me/team-invites: convites endereçados ao e-mail de quem está logado. */
  async myTeamInvites(): Promise<TeamInvite[]> {
    if (IS_DEMO) return demoExtras.myInvites();
    return (await req<(Omit<TeamInvite, "id" | "teamId"> & { id: number | string; teamId: number | string })[]>("/api/me/team-invites")).map((i) => ({ ...i, id: id(i.id), teamId: id(i.teamId) }));
  },
  async acceptTeamInvite(inviteId: string): Promise<Team> {
    if (IS_DEMO) return demoExtras.acceptInvite(inviteId);
    const t = await req<Omit<Team, "id"> & { id: number | string }>(`/api/team-invites/${encodeURIComponent(inviteId)}/accept`, { method: "POST" });
    return { ...t, id: id(t.id) };
  },
  async declineTeamInvite(inviteId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.declineInvite(inviteId);
    await req<void>(`/api/team-invites/${encodeURIComponent(inviteId)}/decline`, { method: "POST" });
  },
  /** GET /api/meetings/{id}/teams: equipes com as quais a reunião está compartilhada (só a dona). */
  async meetingTeams(meetingId: string): Promise<MeetingTeam[]> {
    if (IS_DEMO) return demoExtras.meetingTeams(meetingId);
    return (await req<(Omit<MeetingTeam, "teamId"> & { teamId: number | string })[]>(`/api/meetings/${encodeURIComponent(meetingId)}/teams`)).map((t) => ({ ...t, teamId: id(t.teamId) }));
  },
  /** POST /api/meetings/{id}/teams/{teamId} (idempotente). */
  async shareWithTeam(meetingId: string, teamId: string): Promise<MeetingTeam> {
    if (IS_DEMO) return demoExtras.shareWithTeam(meetingId, teamId);
    const t = await req<Omit<MeetingTeam, "teamId"> & { teamId: number | string }>(`/api/meetings/${encodeURIComponent(meetingId)}/teams/${encodeURIComponent(teamId)}`, { method: "POST" });
    return { ...t, teamId: id(t.teamId) };
  },
  async unshareWithTeam(meetingId: string, teamId: string): Promise<void> {
    if (IS_DEMO) return demoExtras.unshareWithTeam(meetingId, teamId);
    await req<void>(`/api/meetings/${encodeURIComponent(meetingId)}/teams/${encodeURIComponent(teamId)}`, { method: "DELETE" });
  },

  /** GET /live: trechos e notas da reunião ao vivo (409 se ela já não está ao vivo). */
  async getLive(id: string): Promise<LiveView> {
    if (IS_DEMO) return { id, transcribedMs: 0, notesMd: null, notesUpdatedAt: null, segments: [] };
    const r = await req<{ id: string; transcribedMs: number; notesMd: string | null; notesUpdatedAt: string | null; segments: { id: number; startMs: number; endMs: number; text: string }[] }>(
      `/api/meetings/${encodeURIComponent(id)}/live`);
    return { id: String(r.id), transcribedMs: r.transcribedMs, notesMd: r.notesMd, notesUpdatedAt: r.notesUpdatedAt, segments: (r.segments ?? []).map((x) => ({ ...x, id: String(x.id) })) };
  },
  /** POST /live/stop: para a gravação ao vivo e põe a reunião na fila. */
  async stopLive(id: string): Promise<QueueInfo> {
    if (IS_DEMO) return { id };
    return toQueue(await req<{ id: string; queuePosition: number; etaText: string }>(`/api/meetings/${encodeURIComponent(id)}/live/stop`, { method: "POST" }));
  },
  async reprocess(id: string): Promise<QueueInfo> {
    if (IS_DEMO) {
      await demo.reprocess(id);
      return { id };
    }
    return toQueue(await req<{ id: string; queuePosition: number; etaText: string }>(`/api/meetings/${encodeURIComponent(id)}/reprocess`, { method: "POST" }));
  },
  /** Refazer resumo (#462): refaz só o resumo a partir da transcrição salva, em segundo plano. */
  async retrySummary(id: string): Promise<SummaryRetry> {
    if (IS_DEMO) return { running: false, failed: false };
    return req<SummaryRetry>(`/api/meetings/${encodeURIComponent(id)}/summary/retry`, { method: "POST" });
  },
  async summaryRetryStatus(id: string): Promise<SummaryRetry> {
    if (IS_DEMO) return { running: false, failed: false };
    return req<SummaryRetry>(`/api/meetings/${encodeURIComponent(id)}/summary/retry`);
  },
  /** Se a reunião aceita o envio da transcrição por e-mail pelo dono (#503). */
  async participantEmail(id: string): Promise<{ available: boolean }> {
    if (IS_DEMO) return { available: true };
    return req<{ available: boolean }>(`/api/meetings/${encodeURIComponent(id)}/participant-email`);
  },

  async sendTranscript(id: string, emails: string[]): Promise<EnvioTranscricao> {
    if (IS_DEMO) return { sent: emails.length, skipped: 0, limit: null };
    return req<EnvioTranscricao>(`/api/meetings/${encodeURIComponent(id)}/participant-email/send`, { method: "POST", json: { emails } });
  },

  /** Link ativo da reunião (`GET /share`): `null` quando não há link ou ele expirou (404). */
  async getShare(id: string): Promise<ShareInfo | null> {
    if (IS_DEMO) return demo.shareInfo(id);
    try {
      return await req<ShareInfo>(`/api/meetings/${encodeURIComponent(id)}/share`);
    } catch (e) {
      if (e instanceof ApiError && e.status === 404) return null;
      throw e;
    }
  },
  /** Cria ou substitui o link (token novo: o anterior para de abrir). `409` se a reunião não está DONE. */
  async createShare(id: string, includeTranscript: boolean, expiresInDays: number | null, status: Status = "DONE"): Promise<ShareInfo> {
    if (IS_DEMO) {
      if (status !== "DONE") throw new ApiError("A reunião ainda não está pronta.", 409);
      return demo.share(id, includeTranscript, expiresInDays);
    }
    return req<ShareInfo>(`/api/meetings/${encodeURIComponent(id)}/share`, { method: "POST", json: { includeTranscript, expiresInDays } });
  },
  async revokeShare(id: string): Promise<void> {
    if (IS_DEMO) return demo.unshare(id);
    await req<void>(`/api/meetings/${encodeURIComponent(id)}/share`, { method: "DELETE" });
  },
  /**
   * Página pública (`GET /api/public/share/{token}`): sem Authorization e sem cookies, mesmo com sessão aberta.
   * Erros com `code`: SHARE_EXPIRED (410), SHARE_NOT_FOUND (404), SHARE_RATE_LIMITED (429).
   * No modo demo, `demo-carregando` nunca resolve (para ver o estado de carregamento).
   */
  async getPublicShare(token: string): Promise<PublicShare> {
    if (IS_DEMO) {
      const r = await demo.publicShare(token);
      if (r === "loading") return new Promise<PublicShare>(() => {});
      if ("code" in r) throw new ApiError("", r.code === "SHARE_EXPIRED" ? 410 : r.code === "SHARE_RATE_LIMITED" ? 429 : 404, r.code, "demo-0042");
      return r;
    }
    let res: Response;
    try {
      res = await fetch(`${BASE}/api/public/share/${encodeURIComponent(token)}`, { credentials: "omit", cache: "no-store", referrerPolicy: "no-referrer" });
    } catch {
      throw new ApiError("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0);
    }
    const rid = res.headers.get("X-Request-Id") ?? undefined;
    if (!res.ok) {
      const body = await res.json().catch(() => null);
      throw new ApiError(body?.message ?? "", res.status, body?.code ?? undefined, rid);
    }
    const raw = (await res.json()) as Omit<PublicShare, "speakers" | "tasks"> & { speakers: RawSpeaker[]; tasks: (Omit<PublicShare["tasks"][number], "startSec"> & { startSec: number | null })[] };
    return {
      ...raw,
      summary: raw.summary ?? "",
      decisions: raw.decisions ?? [],
      speakers: (raw.speakers ?? []).map(toSpeaker),
      tasks: (raw.tasks ?? []).map((t) => ({ ...t, startSec: t.startSec ?? 0 })),
      segments: raw.includeTranscript ? raw.segments ?? [] : null,
    };
  },
  /**
   * Transcrição pública (`GET /api/public/transcricao/{token}`), enviada a quem participou da reunião (#317).
   * Mesmos erros da página do link: SHARE_NOT_FOUND (404) e SHARE_RATE_LIMITED (429).
   */
  async getPublicTranscript(token: string): Promise<PublicTranscript> {
    if (IS_DEMO) {
      const r = await demo.publicShare(token === "demo" ? "demo" : token);
      if (r === "loading") return new Promise<PublicTranscript>(() => {});
      if ("code" in r) throw new ApiError("", r.code === "SHARE_RATE_LIMITED" ? 429 : 404, r.code === "SHARE_RATE_LIMITED" ? r.code : "SHARE_NOT_FOUND", "demo-0042");
      return { title: r.title, createdAt: r.createdAt, durationSec: r.durationSec, speakers: r.speakers, segments: r.segments ?? [] };
    }
    let res: Response;
    try {
      res = await fetch(`${BASE}/api/public/transcricao/${encodeURIComponent(token)}`, { credentials: "omit", cache: "no-store", referrerPolicy: "no-referrer" });
    } catch {
      throw new ApiError("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0);
    }
    const rid = res.headers.get("X-Request-Id") ?? undefined;
    if (!res.ok) {
      const body = await res.json().catch(() => null);
      throw new ApiError(body?.message ?? "", res.status, body?.code ?? undefined, rid);
    }
    const raw = (await res.json()) as Omit<PublicTranscript, "speakers"> & { speakers: RawSpeaker[] };
    return { ...raw, speakers: (raw.speakers ?? []).map(toSpeaker), segments: raw.segments ?? [] };
  },

  // ---- tarefas e perguntas
  /** `GET /api/tasks`; com uma equipe, `?scope=equipe:{id}` (`ScopeController`). "minhas" não manda o parâmetro. */
  async listTasks(done?: boolean, scope: Scope = "minhas"): Promise<Task[]> {
    if (IS_DEMO) return demo.tasks(done, scope);
    const p = new URLSearchParams();
    if (done !== undefined) p.set("done", String(done));
    if (scope !== "minhas") p.set("scope", scope);
    const qs = p.toString();
    return (await req<RawTask[]>(`/api/tasks${qs ? `?${qs}` : ""}`)).map(toTask);
  },
  async setTaskDone(id: string, done: boolean): Promise<Task | null> {
    if (IS_DEMO) return demo.setTask(id, done);
    return toTask(await req<RawTask>(`/api/tasks/${encodeURIComponent(id)}`, { method: "PATCH", json: { done } }));
  },
  async addTask(meetingId: string, text: string): Promise<Task | null> {
    if (IS_DEMO) return demo.addTask(meetingId, text);
    return toTask(await req<RawTask>(`/api/meetings/${encodeURIComponent(meetingId)}/tasks`, { method: "POST", json: { text } }));
  },
  /** `POST /api/ask`. */
  async ask(question: string): Promise<Answer> {
    if (IS_DEMO) return demo.ask(question);
    return req<Answer>("/api/ask", { method: "POST", json: { question } });
  },
  /** GET /api/ask/history: as perguntas recentes de quem está logado, mais nova primeiro. */
  async askHistory(limit = 20): Promise<AskHistoryItem[]> {
    if (IS_DEMO) return demo.askHistory(limit);
    return req<AskHistoryItem[]>(`/api/ask/history?limit=${limit}`);
  },
  async deleteAskHistory(id: string): Promise<void> {
    if (IS_DEMO) return demo.deleteAskHistory(id);
    await req<void>(`/api/ask/history/${encodeURIComponent(id)}`, { method: "DELETE" });
  },
};
