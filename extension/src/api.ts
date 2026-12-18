// Cliente da API da Ouvira (docs/api-contrato.md). Sem apiUrl, roda em modo demo.
import { config, googleConfigurado, isDemo } from "./config";
import { QUANTAS_RECENTES, recentesDemo, type ReuniaoResumo } from "./recentes";
import type { Auth, MeetingType, Usage, User } from "./types";
import { precisaRenovar } from "./sessao";
import { corpoFalantes, type Turno } from "./turnos";

export const DEMO_CODE = "123456";

export class ApiError extends Error {}

/** Sem Retry-After legível, espera um minuto (a janela curta da API é de um minuto). */
const ESPERA_PADRAO_S = 60;
/** Nunca espera mais que uma hora (a janela longa da API). */
const ESPERA_MAX_S = 3600;

/** 429 da API: quanto esperar antes de tentar de novo. */
export class LimiteDeEnvio extends ApiError {
  readonly esperaS: number;
  constructor(message: string, esperaS: number) {
    super(message);
    this.esperaS = esperaS;
  }
}

/** Lê o Retry-After (segundos ou data HTTP). Cai no padrão quando falta ou não dá para ler. */
export function lerRetryAfter(valor: string | null, agoraMs = Date.now()): number {
  const v = valor?.trim();
  if (v) {
    const s = Number(v);
    if (Number.isFinite(s) && s >= 0) return Math.min(Math.max(1, Math.ceil(s)), ESPERA_MAX_S);
    const data = Date.parse(v);
    if (!Number.isNaN(data)) return Math.min(Math.max(1, Math.ceil((data - agoraMs) / 1000)), ESPERA_MAX_S);
  }
  return ESPERA_PADRAO_S;
}

const DEMO_USER: User = { id: "demo", name: "Pessoa Demo", email: "demo@ouvira.app", avatarUrl: null };
const wait = (ms: number) => new Promise((r) => setTimeout(r, ms));

export async function getToken(): Promise<string | null> {
  return ((await chrome.storage.local.get("auth")).auth as Auth | undefined)?.token ?? null;
}
export async function getAuth(): Promise<Auth | null> {
  return ((await chrome.storage.local.get("auth")).auth as Auth | undefined) ?? null;
}
export async function saveAuth(a: Auth) { await chrome.storage.local.set({ auth: a }); await chrome.storage.local.remove("sessaoExpirada"); }
export async function clearAuth() { await chrome.storage.local.remove("auth"); }

/** Frases do popup para os dois casos da #169. */
export const MSG_SESSAO_EXPIRADA = "Sua sessão expirou. Entre de novo.";
export const MSG_API_FORA = "Não conseguimos falar com a Ouvira agora. Tente de novo em instantes.";

/** 401: o token não vale mais. Sai da conta e marca, para a tela de entrar explicar o porquê. */
async function sessaoExpirou() {
  await chrome.storage.local.set({ sessaoExpirada: true });
  await clearAuth();
}
/** API fora: sem resposta (rede, DNS, CORS) ou erro do servidor/proxy. */
const apiFora = (status: number) => status >= 500 || status === 0;

async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  const token = await getToken();
  let res: Response;
  try {
    res = await fetch(config.apiUrl + path, {
      method,
      headers: { ...(body ? { "Content-Type": "application/json" } : {}), ...(token ? { Authorization: `Bearer ${token}` } : {}) },
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(MSG_API_FORA);
  }
  if (res.status === 401) {
    // Login e verificação do código respondem 401 para código errado: aí não é sessão expirada.
    if (token) { await sessaoExpirou(); throw new ApiError(MSG_SESSAO_EXPIRADA); }
  }
  if (apiFora(res.status)) throw new ApiError(MSG_API_FORA);
  if (!res.ok) {
    let msg = "Algo deu errado. Tente de novo.";
    try { msg = (await res.json()).message ?? msg; } catch { /* sem corpo */ }
    throw new ApiError(msg);
  }
  return res.status === 204 ? (undefined as T) : ((await res.json()) as T);
}

/**
 * Token do Turnstile para o login por e-mail. Com config.turnstile, abre a página do web
 * (/extensao/captcha/) por launchWebAuthFlow e lê o token no fragmento da volta. Sem, manda vazio.
 * Roda no service worker: o popup fecha quando a janela da verificação abre.
 */
async function captchaToken(): Promise<string> {
  if (!config.turnstile) return "";
  const url = `${config.appUrl.replace(/\/+$/, "")}/extensao/captcha/?` + new URLSearchParams({ redirect_uri: chrome.identity.getRedirectURL() });
  let result: string | undefined;
  try { result = await chrome.identity.launchWebAuthFlow({ url, interactive: true }); }
  catch { throw new ApiError("A verificação anti-robô foi fechada. Tente de novo."); }
  const token = new URLSearchParams((result ?? "").split("#")[1] ?? "").get("turnstile");
  if (!token) throw new ApiError("A verificação anti-robô não terminou. Tente de novo.");
  return token;
}

export async function startEmailLogin(email: string): Promise<void> {
  if (isDemo()) { await wait(500); return; }
  await call("POST", "/api/auth/email/start", { email, turnstileToken: await captchaToken() });
}

export async function verifyEmailCode(email: string, code: string): Promise<Auth> {
  if (isDemo()) {
    await wait(500);
    if (code !== DEMO_CODE) throw new ApiError("Código inválido ou expirado.");
    return { token: "demo-token", user: { ...DEMO_USER, email } };
  }
  return call<Auth>("POST", "/api/auth/email/verify", { email, code });
}

/** Login com Google via chrome.identity.launchWebAuthFlow (fluxo implícito com id_token). */
export async function loginWithGoogle(): Promise<Auth> {
  if (isDemo()) { await wait(600); return { token: "demo-token", user: DEMO_USER }; }
  if (!googleConfigurado(config.googleClientId)) {
    throw new ApiError("Login com Google ainda não configurado. Use o e-mail.");
  }
  const redirect = chrome.identity.getRedirectURL();
  const nonce = crypto.randomUUID();
  const url = "https://accounts.google.com/o/oauth2/v2/auth?" + new URLSearchParams({
    client_id: config.googleClientId, response_type: "id_token", redirect_uri: redirect,
    scope: "openid email profile", nonce, prompt: "select_account",
  });
  let result: string | undefined;
  try { result = await chrome.identity.launchWebAuthFlow({ url, interactive: true }); }
  catch { throw new ApiError("Login com Google cancelado."); }
  const idToken = new URLSearchParams((result ?? "").split("#")[1] ?? "").get("id_token");
  if (!idToken) throw new ApiError("O Google não devolveu o login. Tente de novo.");
  return call<Auth>("POST", "/api/auth/google", { idToken });
}

export async function getUsage(): Promise<Usage> {
  if (isDemo()) return { minutesUsed: 192, minutesLimit: 600, minutesToday: 48, dailyLimit: 90 };
  return (await call<{ usage: Usage }>("GET", "/api/me")).usage;
}

let renovando: Promise<void> | null = null;

/**
 * Troca o token por um novo (POST /api/auth/refresh) quando faltam menos de 3 dias para vencer (#230).
 * Uma chamada por vez (quem chega junto espera a mesma). 401 vira o aviso de sessão expirada (em `call`);
 * outra falha fica para a próxima vez, porque o token atual ainda vale. Nunca rejeita.
 */
export function renovarSessao(agora = Date.now()): Promise<void> {
  if (renovando) return renovando;
  renovando = (async () => {
    try {
      if (isDemo()) return;
      const atual = await getAuth();
      if (!atual || !precisaRenovar(atual.token, agora)) return;
      const nova = await call<Partial<Auth>>("POST", "/api/auth/refresh");
      if (nova?.token) await saveAuth({ token: nova.token, user: nova.user ?? atual.user });
    } catch {
      /* 401 já saiu da conta em `call`; o resto tenta de novo depois */
    } finally {
      renovando = null;
    }
  })();
  return renovando;
}

/** Últimas reuniões da conta (#196). O `limit` vem da paginação (#186); sem ela, a API manda todas e corta aqui. */
export async function ultimasReunioes(): Promise<ReuniaoResumo[]> {
  if (isDemo()) return recentesDemo();
  return (await call<ReuniaoResumo[]>("GET", `/api/meetings?limit=${QUANTAS_RECENTES}`)).slice(0, QUANTAS_RECENTES);
}

/** Status de uma reunião (GET /api/meetings/{id}), para o popup saber quando ela ficou pronta (#252). */
export async function statusDaReuniao(id: string): Promise<string> {
  if (isDemo()) return "DONE";
  return (await call<{ status: string }>("GET", `/api/meetings/${encodeURIComponent(id)}`)).status;
}

/** #473: feedback do popup (POST /api/feedback). `context` leva a versão da extensão e a plataforma da aba. */
export async function enviarFeedback(text: string, context: string): Promise<void> {
  if (isDemo()) { await wait(400); return; }
  await call("POST", "/api/feedback", { text: text.trim(), context });
}

export async function logout(): Promise<void> {
  if (!isDemo()) { try { await call("POST", "/api/auth/logout"); } catch { /* segue */ } }
  await clearAuth();
  await chrome.storage.local.remove("sessaoExpirada"); // saiu porque quis
}

/**
 * Envia o áudio (POST /api/meetings, multipart) com progresso. Usado no documento offscreen,
 * onde o Blob vive. Em modo demo, simula o progresso.
 */
export function uploadMeeting(
  blob: Blob, opts: { title: string; type: MeetingType; token: string | null; apiUrl: string; speakers?: Turno[] },
  onProgress: (loaded: number, total: number) => void,
): Promise<{ id: string }> {
  if (!opts.apiUrl) {
    return new Promise((resolve) => {
      let loaded = 0;
      const total = blob.size || 1;
      const t = setInterval(() => {
        loaded = Math.min(total, loaded + total / 20);
        onProgress(loaded, total);
        if (loaded >= total) { clearInterval(t); resolve({ id: "demo-" + Date.now() }); }
      }, 150);
    });
  }
  return new Promise((resolve, reject) => {
    const form = new FormData();
    form.append("file", blob, "reuniao.webm");
    form.append("title", opts.title);
    form.append("type", opts.type);
    form.append("source", "extension");
    // #471: quem o Meet mostrou falando, para a transcrição sair com os nomes (#470).
    const falantes = corpoFalantes(opts.speakers);
    if (falantes) form.append("speakers", falantes);
    const xhr = new XMLHttpRequest();
    xhr.open("POST", opts.apiUrl + "/api/meetings");
    if (opts.token) xhr.setRequestHeader("Authorization", `Bearer ${opts.token}`);
    xhr.upload.onprogress = (e) => e.lengthComputable && onProgress(e.loaded, e.total);
    xhr.onerror = () => reject(new ApiError(MSG_API_FORA));
    xhr.onload = () => {
      if (xhr.status === 401 && opts.token) { void sessaoExpirou(); reject(new ApiError(MSG_SESSAO_EXPIRADA)); return; }
      if (apiFora(xhr.status)) { reject(new ApiError(MSG_API_FORA)); return; }
      if (xhr.status === 429) {
        // Limite de envios (#176/#185): quem decide esperar e reenviar é o enviarComEspera (src/adiado.ts).
        let m = "Você enviou muitos áudios em pouco tempo.";
        try { m = JSON.parse(xhr.responseText).message ?? m; } catch { /* */ }
        reject(new LimiteDeEnvio(m, lerRetryAfter(xhr.getResponseHeader("Retry-After"))));
        return;
      }
      if (xhr.status >= 200 && xhr.status < 300) {
        try { resolve({ id: String(JSON.parse(xhr.responseText).id) }); } catch { reject(new ApiError("Resposta inesperada da API.")); }
      } else {
        let m = "O envio falhou. Tente de novo.";
        try { m = JSON.parse(xhr.responseText).message ?? m; } catch { /* */ }
        reject(new ApiError(m));
      }
    };
    xhr.send(form);
  });
}
