import { DEMO_CODE, demo, demoUser, demoUserFor } from "./demo";
import type { Answer, Me, Meeting, MeetingSummary, MeetingType, ShareInfo, Speaker, Status, Task, User } from "./types";

const BASE = process.env.NEXT_PUBLIC_API_URL?.replace(/\/+$/, "");
export const IS_DEMO = !BASE;

const TOKEN_KEY = "ouvira.token";
const DEMO_USER_KEY = "ouvira.demo.user";

export class ApiError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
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
    throw new ApiError(body?.message ?? "Não deu certo. Tente de novo em instantes.", res.status);
  }
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}

const wait = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));

export const api = {
  // ---- autenticação
  async loginGoogle(idToken: string): Promise<User> {
    if (IS_DEMO) {
      await wait(600);
      setToken("demo-token");
      writeDemoUser(demoUser);
      return demoUser;
    }
    const r = await req<{ token: string; user: User }>("/api/auth/google", { method: "POST", json: { idToken } });
    setToken(r.token);
    return r.user;
  },
  async emailStart(email: string, turnstileToken: string): Promise<void> {
    if (IS_DEMO) return wait(700);
    await req<void>("/api/auth/email/start", { method: "POST", json: { email, turnstileToken } });
  },
  async emailVerify(email: string, code: string): Promise<User> {
    if (IS_DEMO) {
      await wait(600);
      if (code !== DEMO_CODE) throw new ApiError("Código inválido ou expirado. Confira os 6 dígitos ou peça um novo.", 400);
      const u = demoUserFor(email);
      setToken("demo-token");
      writeDemoUser(u);
      return u;
    }
    const r = await req<{ token: string; user: User }>("/api/auth/email/verify", { method: "POST", json: { email, code } });
    setToken(r.token);
    return r.user;
  },
  async me(): Promise<Me> {
    if (IS_DEMO) {
      if (!getToken()) throw new ApiError("Sessão expirada.", 401);
      return demo.me(readDemoUser());
    }
    return req<Me>("/api/me");
  },
  async updateName(name: string): Promise<void> {
    if (IS_DEMO) return writeDemoUser({ ...readDemoUser(), name });
    await req<void>("/api/me", { method: "PATCH", json: { name } });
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

  // ---- reuniões
  async listMeetings(q = "", status: Status | "" = ""): Promise<MeetingSummary[]> {
    if (IS_DEMO) return demo.list(q, status);
    const p = new URLSearchParams({ q, status });
    return req<MeetingSummary[]>(`/api/meetings?${p}`);
  },
  async getMeeting(id: string): Promise<Meeting | null> {
    if (IS_DEMO) return demo.get(id);
    try {
      return await req<Meeting>(`/api/meetings/${encodeURIComponent(id)}`);
    } catch (e) {
      if (e instanceof ApiError && e.status === 404) return null;
      throw e;
    }
  },
  async createMeeting(file: File, title: string, type: MeetingType, durationSec: number): Promise<{ id: string }> {
    if (IS_DEMO) return demo.create(file, title, type, durationSec);
    const f = new FormData();
    f.append("file", file);
    f.append("title", title);
    f.append("type", type);
    f.append("source", "upload");
    return req<{ id: string }>("/api/meetings", { method: "POST", body: f });
  },
  async patchMeeting(id: string, p: { title?: string; summary?: string; speakers?: Speaker[] }): Promise<Meeting | null> {
    if (IS_DEMO) return demo.patch(id, p);
    return req<Meeting>(`/api/meetings/${encodeURIComponent(id)}`, { method: "PATCH", json: p });
  },
  async deleteMeeting(id: string): Promise<void> {
    if (IS_DEMO) return demo.remove(id);
    await req<void>(`/api/meetings/${encodeURIComponent(id)}`, { method: "DELETE" });
  },
  /** Fora do contrato v0.1: `POST /api/meetings/{id}/reprocess`. */
  async reprocess(id: string): Promise<void> {
    if (IS_DEMO) return demo.reprocess(id);
    await req<void>(`/api/meetings/${encodeURIComponent(id)}/reprocess`, { method: "POST" });
  },
  /** Fora do contrato v0.1: `GET/POST/DELETE /api/meetings/{id}/share`. */
  async getShare(id: string): Promise<ShareInfo | null> {
    if (IS_DEMO) return demo.shareInfo(id);
    try {
      return await req<ShareInfo>(`/api/meetings/${encodeURIComponent(id)}/share`);
    } catch {
      return null;
    }
  },
  async createShare(id: string, includeTranscript: boolean, days: number | null): Promise<ShareInfo> {
    if (IS_DEMO) return demo.share(id, includeTranscript, days);
    return req<ShareInfo>(`/api/meetings/${encodeURIComponent(id)}/share`, { method: "POST", json: { includeTranscript, days } });
  },
  async revokeShare(id: string): Promise<void> {
    if (IS_DEMO) return demo.unshare(id);
    await req<void>(`/api/meetings/${encodeURIComponent(id)}/share`, { method: "DELETE" });
  },

  // ---- tarefas e perguntas
  async listTasks(done?: boolean): Promise<Task[]> {
    if (IS_DEMO) return demo.tasks(done);
    return req<Task[]>(`/api/tasks${done === undefined ? "" : `?done=${done}`}`);
  },
  async setTaskDone(id: string, done: boolean): Promise<Task | null> {
    if (IS_DEMO) return demo.setTask(id, done);
    return req<Task>(`/api/tasks/${encodeURIComponent(id)}`, { method: "PATCH", json: { done } });
  },
  /** Fora do contrato v0.1: `POST /api/meetings/{id}/tasks`. */
  async addTask(meetingId: string, text: string): Promise<Task | null> {
    if (IS_DEMO) return demo.addTask(meetingId, text);
    return req<Task>(`/api/meetings/${encodeURIComponent(meetingId)}/tasks`, { method: "POST", json: { text } });
  },
  async ask(question: string): Promise<Answer> {
    if (IS_DEMO) return demo.ask(question);
    return req<Answer>("/api/ask", { method: "POST", json: { question } });
  },
};
