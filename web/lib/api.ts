import { DEMO_CODE, demo, demoInviteCheck, demoUser, demoUserFor } from "./demo";
import type { Answer, IntegrationId, Me, Meeting, MeetingSummary, MeetingType, Preferences, PublicShare, QueueInfo, Scope, Segment, ShareInfo, Speaker, Status, Task, User } from "./types";

export const BASE = process.env.NEXT_PUBLIC_API_URL?.replace(/\/+$/, "");
export const IS_DEMO = !BASE;

const TOKEN_KEY = "ouvira.token";
const DEMO_USER_KEY = "ouvira.demo.user";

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

// ---- formas cruas da API (dto/ em Java) -> tipos do app
/** Ordem igual a SpeakerPalette.java e a spk-1..6 (app/globals.css). LEGADO: a paleta terracota, para reuniões já salvas. */
const PALETTE = ["#0F766E", "#86198F", "#A16207", "#C2410C", "#4D7C0F", "#BE185D"];
const LEGADO = ["#C2410C", "#0F766E", "#7C3AED", "#B45309", "#2563EB", "#BE185D"];
type RawSpeaker = { label: string; name: string; color: string };
type RawTask = { id: number; meetingId: number; meetingTitle: string; text: string; owner: string | null; due: string | null; done: boolean; startSec: number | null };
type RawUser = { id: number | string; name: string | null; email: string; avatarUrl: string | null };
const toUser = (u: RawUser): User => ({ id: String(u.id), name: u.name, email: u.email, avatarUrl: u.avatarUrl });
const toSpeaker = (s: RawSpeaker, i: number): Speaker => {
  const cor = s.color?.toUpperCase() ?? "";
  const k = PALETTE.includes(cor) ? PALETTE.indexOf(cor) : LEGADO.indexOf(cor);
  return { label: s.label, name: s.name, color: k >= 0 ? k : i };
};
const toTask = (t: RawTask): Task => ({ id: String(t.id), meetingId: String(t.meetingId), meetingTitle: t.meetingTitle, text: t.text, owner: t.owner, due: t.due, done: t.done, startSec: t.startSec ?? 0 });
const toQueue = (q: { id?: number; queuePosition?: number; etaText?: string }): QueueInfo => ({ id: String(q.id ?? ""), queuePosition: q.queuePosition, etaText: q.etaText });
/** Etapa do pipeline (MeetingPipeline) -> 1..4 das etapas desenhadas. */
export function stepNumber(step: string | null | undefined): number {
  switch (step) {
    case "TRANSCRIBE": return 2;
    case "DIARIZE": case "ALIGN": return 3;
    case "SUMMARIZE": case "SAVE": case "FINALIZE": case "DONE": return 4;
    default: return 1;
  }
}
type RawMeeting = { id: number; title: string; type: MeetingType; status: Status; durationSec: number | null; createdAt: string; speakers: RawSpeaker[]; segments: Segment[]; summary: string | null; decisions: string[]; tasks: RawTask[]; queuePosition?: number | null; etaText?: string | null; errorCode?: string | null; hasAudio?: boolean; topics?: Meeting["topics"]; openQuestions?: Meeting["openQuestions"]; speakingTime?: Meeting["speakingTime"]; coach?: Meeting["coach"] };
const toMeeting = (m: RawMeeting): Meeting => ({
  id: String(m.id), title: m.title, type: m.type, status: m.status, durationSec: m.durationSec ?? 0, createdAt: m.createdAt,
  speakers: (m.speakers ?? []).map(toSpeaker), segments: m.segments ?? [], summary: m.summary ?? "", decisions: m.decisions ?? [], tasks: (m.tasks ?? []).map(toTask),
  queuePosition: m.queuePosition ?? undefined, etaText: m.etaText ?? undefined, errorCode: m.errorCode || undefined,
  // Pontos de extensão: só existem se o JSON trouxer.
  hasAudio: m.hasAudio, topics: m.topics, openQuestions: m.openQuestions, speakingTime: m.speakingTime, coach: m.coach,
});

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
    throw new ApiError("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0);
  }
  if (!res.ok) {
    const body = await res.json().catch(() => null);
    if (res.status === 401 && !path.startsWith("/api/auth/")) expireSession();
    const rid = res.headers.get("X-Request-Id") ?? undefined;
    const msg = res.status === 429 ? "Muitas tentativas seguidas. Espere um minuto e tente de novo." : (body?.message ?? "Não deu certo. Tente de novo em instantes.");
    throw new ApiError(msg, res.status, body?.code ?? body?.errorCode ?? undefined, rid);
  }
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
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
      reject(new ApiError(body?.message ?? fallback, xhr.status));
    };
    xhr.send(f);
  });
}

const wait = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));
const INVITE_MSG: Record<string, string> = {
  INVITE_INVALID: "Este convite não é válido. Confira o link do e-mail.",
  INVITE_EXPIRED: "Este convite expirou.",
  INVITE_ALREADY_USED: "Este convite já foi usado.",
  INVITE_EMAIL_MISMATCH: "Este convite foi enviado para outro e-mail.",
  INVITE_REQUIRED: "O Ouvira está em beta fechado. Se você estiver na lista, vai receber o convite por e-mail.",
};
/** Demo: o "servidor" confere o convite no login, como a API. */
function demoInvite(inviteCode: string | undefined, email: string | null) {
  const code = demoInviteCheck(inviteCode, email);
  if (code) throw new ApiError(INVITE_MSG[code], 403, code, "demo-req-0001");
}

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
      return demo.me(readDemoUser());
    }
    const r = await req<RawUser & { usage: Me["usage"]; notifyEmail?: boolean; preferences?: Me["preferences"]; integrations?: Me["integrations"]; teams?: Me["teams"] }>("/api/me");
    return { ...toUser(r), usage: r.usage, notifyEmail: r.notifyEmail, preferences: r.preferences, integrations: r.integrations, teams: r.teams };
  },
  async updateName(name: string): Promise<void> {
    if (IS_DEMO) return writeDemoUser({ ...readDemoUser(), name });
    await req<void>("/api/me", { method: "PATCH", json: { name } });
  },
  /** Preferência de aviso por e-mail (PATCH /api/me, campo opcional no backend). */
  async setNotifyEmail(notifyEmail: boolean): Promise<void> {
    if (IS_DEMO) return;
    await req<void>("/api/me", { method: "PATCH", json: { notifyEmail } });
  },
  /** Ponto de extensão: PATCH /api/me { preferences }. Contrato final ainda a ligar. */
  async setPreferences(p: Preferences): Promise<void> {
    if (IS_DEMO) return;
    await req<void>("/api/me", { method: "PATCH", json: { preferences: p } });
  },
  async logout(): Promise<void> {
    if (!IS_DEMO) await req<void>("/api/auth/logout", { method: "POST" }).catch(() => {});
    setToken(null);
  },
  async deleteAccount(): Promise<void> {
    if (IS_DEMO) await wait(700);
    else await req<void>("/api/me", { method: "DELETE" });
    setToken(null);
  },

  // ---- beta fechado (proposta: rotas ainda não existem na API; atrás de FEATURES.invites / FEATURES.feedback)
  /** POST /api/feedback { text (até 2000), rating? 1-5, meetingId?, context? (até 100) } -> 201. 429 acima de 10/min. */
  async sendFeedback(f: { rating: number | null; text: string; meetingId?: string; context: string }): Promise<void> {
    if (IS_DEMO) {
      await wait(900);
      if (/erro/i.test(f.text)) throw new ApiError("Não conseguimos enviar agora.", 503, undefined, "demo-req-0002");
      return;
    }
    const body = { text: f.text.slice(0, 2000), context: f.context.slice(0, 100), ...(f.rating ? { rating: f.rating } : {}), ...(f.meetingId && /^\d+$/.test(f.meetingId) ? { meetingId: Number(f.meetingId) } : {}) };
    await req<void>("/api/feedback", { method: "POST", json: body });
  },

  // ---- reuniões
  async listMeetings(q = "", status: Status | "" = "", scope: Scope = "mine"): Promise<MeetingSummary[]> {
    if (IS_DEMO) return demo.list(q, status);
    const p = new URLSearchParams({ q, status });
    if (scope === "team") p.set("scope", "team");
    const r = await req<{ id: number; title: string; type: MeetingType; durationSec: number | null; createdAt: string; status: Status; speakers: RawSpeaker[] }[]>(`/api/meetings?${p}`);
    return r.map((m) => ({ id: String(m.id), title: m.title, type: m.type, durationSec: m.durationSec ?? 0, createdAt: m.createdAt, status: m.status, speakers: m.speakers?.length ?? 0 }));
  },
  async getMeeting(id: string): Promise<Meeting | null> {
    if (IS_DEMO) return demo.get(id);
    // Ids da API são numéricos; outro valor daria 400/500 no Spring.
    if (!/^\d+$/.test(id)) return null;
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
  /** Ponto de extensão: baixa o áudio guardado (GET /api/meetings/{id}/audio, com Authorization) e devolve um blob: URL para o <audio>. */
  async audioUrl(id: string): Promise<string> {
    const headers: Record<string, string> = {};
    const token = getToken();
    if (token) headers.Authorization = `Bearer ${token}`;
    const res = await fetch(`${BASE}/api/meetings/${encodeURIComponent(id)}/audio`, { headers });
    if (!res.ok) throw new ApiError("Não foi possível carregar o áudio.", res.status);
    return URL.createObjectURL(await res.blob());
  },
  /** Ponto de extensão: DELETE /api/meetings/{id}/audio (apaga só o áudio; a transcrição fica). */
  async deleteAudio(id: string): Promise<void> {
    if (IS_DEMO) return;
    await req<void>(`/api/meetings/${encodeURIComponent(id)}/audio`, { method: "DELETE" });
  },
  /** Ponto de extensão: POST /api/meetings/{id}/send { target } (Notion, Trello ou Slack). */
  async sendTo(id: string, target: IntegrationId): Promise<void> {
    if (IS_DEMO) return;
    await req<void>(`/api/meetings/${encodeURIComponent(id)}/send`, { method: "POST", json: { target } });
  },
  async reprocess(id: string): Promise<QueueInfo> {
    if (IS_DEMO) {
      await demo.reprocess(id);
      return { id };
    }
    return toQueue(await req<{ id: number; queuePosition: number; etaText: string }>(`/api/meetings/${encodeURIComponent(id)}/reprocess`, { method: "POST" }));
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

  // ---- tarefas e perguntas
  async listTasks(done?: boolean): Promise<Task[]> {
    if (IS_DEMO) return demo.tasks(done);
    return (await req<RawTask[]>(`/api/tasks${done === undefined ? "" : `?done=${done}`}`)).map(toTask);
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
};
