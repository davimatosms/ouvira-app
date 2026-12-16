// Service worker: guarda o estado da gravação e coordena o documento offscreen (MediaRecorder).
import { startEmailLogin } from "./api";
import { config } from "./config";
import { elapsedMs, type LoginPendente, type Msg, type RecState } from "./types";

const getRec = async () => (await chrome.storage.local.get("rec")).rec as RecState | undefined;
const setRec = async (s: RecState | undefined) => {
  if (s) await chrome.storage.local.set({ rec: s }); else await chrome.storage.local.remove("rec");
  const on = s?.status === "recording" || s?.status === "paused";
  await chrome.action.setBadgeText({ text: on ? "REC" : "" });
  await chrome.action.setBadgeBackgroundColor({ color: "#DC2626" });
};

async function hasOffscreen() {
  const ctx = await chrome.runtime.getContexts({ contextTypes: [chrome.runtime.ContextType.OFFSCREEN_DOCUMENT] });
  return ctx.length > 0;
}
async function ensureOffscreen() {
  if (await hasOffscreen()) return;
  await chrome.offscreen.createDocument({
    url: "offscreen.html",
    reasons: [chrome.offscreen.Reason.USER_MEDIA],
    justification: "Gravar o áudio da aba da reunião com MediaRecorder.",
  });
}
const toOffscreen = (m: Msg) => chrome.runtime.sendMessage(m) as Promise<{ ok: boolean; error?: string } | undefined>;

async function handle(m: Msg, sender: chrome.runtime.MessageSender): Promise<unknown> {
  if (m.to !== "background") return;
  const rec = await getRec();
  switch (m.type) {
    case "whoami": return { tabId: sender.tab?.id ?? null };
    case "email-start": {
      // Pede o código aqui, não no popup: a janela da verificação anti-robô fecha o popup.
      const set = (p: LoginPendente) => chrome.storage.local.set({ loginPendente: p });
      await set({ email: m.email, sentAt: 0 });
      try {
        await startEmailLogin(m.email);
      } catch (e) {
        await chrome.storage.local.remove("loginPendente");
        return { ok: false, error: (e as Error).message };
      }
      await set({ email: m.email, sentAt: Date.now() });
      return { ok: true };
    }
    case "start": {
      if (rec && (rec.status === "recording" || rec.status === "paused" || rec.status === "uploading")) {
        return { ok: false, error: "Já existe uma gravação em andamento." };
      }
      await ensureOffscreen();
      const token = ((await chrome.storage.local.get("auth")).auth as { token: string } | undefined)?.token ?? null;
      // O estado nasce antes do offscreen abrir a reunião ao vivo, para o "live-on" ter onde gravar.
      await setRec({
        status: "recording", tabId: m.tabId, platform: m.platform, title: m.title, type: m.meetingType,
        startedAt: Date.now(), accumulatedMs: 0, progress: 0, uploadedBytes: 0, totalBytes: 0,
      });
      const r = await toOffscreen({ to: "offscreen", type: "start", streamId: m.streamId, mic: m.mic, token, apiUrl: config.apiUrl, title: m.title });
      if (!r?.ok) { await setRec(undefined); await closeOffscreen(); return { ok: false, error: r?.error ?? "Não foi possível capturar o áudio." }; }
      // O tempo conta a partir de quando o MediaRecorder começou (abrir a reunião ao vivo leva um instante).
      const atual = await getRec();
      if (atual?.status === "recording") await setRec({ ...atual, startedAt: Date.now() });
      return { ok: true };
    }
    case "pause":
      if (rec?.status === "recording") {
        await toOffscreen({ to: "offscreen", type: "pause" });
        await setRec({ ...rec, status: "paused", accumulatedMs: elapsedMs(rec) });
      }
      return;
    case "resume":
      if (rec?.status === "paused") {
        await toOffscreen({ to: "offscreen", type: "resume" });
        await setRec({ ...rec, status: "recording", startedAt: Date.now() });
      }
      return;
    case "stop": {
      if (!rec || (rec.status !== "recording" && rec.status !== "paused")) return;
      const token = ((await chrome.storage.local.get("auth")).auth as { token: string } | undefined)?.token ?? null;
      await setRec({ ...rec, status: "uploading", accumulatedMs: elapsedMs(rec), progress: 0, semSom: false });
      await toOffscreen({ to: "offscreen", type: "stop", token, title: rec.title, meetingType: rec.type, apiUrl: config.apiUrl });
      return;
    }
    case "upload-progress":
      if (rec?.status === "uploading") {
        await setRec({ ...rec, progress: m.total ? m.loaded / m.total : 0, uploadedBytes: m.loaded, totalBytes: m.total, adiadoAte: undefined });
      }
      return;
    case "upload-done":
      if (rec) await setRec({ ...rec, status: "done", progress: 1, meetingId: m.meetingId, accumulatedMs: elapsedMs(rec) });
      await closeOffscreen();
      return;
    case "upload-error":
      if (rec) await setRec({ ...rec, status: "error", error: m.error, retryable: !!m.retryable, adiadoAte: undefined, downloadUrl: m.downloadUrl });
      // Com o áudio guardado no offscreen, ele fica aberto para "Tentar de novo".
      if (!m.retryable) await closeOffscreen();
      return;
    case "upload-delayed":
      // #185: limite de envios da API; o offscreen espera o Retry-After e tenta de novo sozinho.
      if (rec?.status === "uploading") await setRec({ ...rec, adiadoAte: m.until, progress: 0, uploadedBytes: 0 });
      return;
    case "live-on":
      if (rec && (rec.status === "recording" || rec.status === "paused")) await setRec({ ...rec, live: true, meetingId: m.meetingId });
      return;
    case "sem-som":
      if (rec && (rec.status === "recording" || rec.status === "paused")) await setRec({ ...rec, semSom: m.semSom });
      return;
    case "live-off":
      if (rec) await setRec({ ...rec, live: false, liveError: m.error });
      return;
    case "retry-upload": {
      if (rec?.status !== "error" || !rec.retryable || !(await hasOffscreen())) return { ok: false };
      const token = ((await chrome.storage.local.get("auth")).auth as { token: string } | undefined)?.token ?? null;
      await setRec({ ...rec, status: "uploading", progress: 0, uploadedBytes: 0, totalBytes: 0, error: undefined, retryable: false, downloadUrl: undefined });
      await toOffscreen({ to: "offscreen", type: "retry", token, apiUrl: config.apiUrl });
      return { ok: true };
    }
    case "dismiss":
      await setRec(undefined);
      await closeOffscreen(); // descarta a gravação que não subiu, se houver
      return;
  }
}

async function closeOffscreen() {
  if (await hasOffscreen()) await chrome.offscreen.closeDocument();
}

chrome.runtime.onMessage.addListener((m: Msg, sender, sendResponse) => {
  if (m?.to !== "background") return false;
  handle(m, sender).then(sendResponse, (e) => sendResponse({ ok: false, error: String(e) }));
  return true;
});

// Se o navegador reiniciar no meio de uma gravação, o estado fica órfão: limpa.
chrome.runtime.onStartup.addListener(async () => {
  const rec = await getRec();
  if (rec && !(await hasOffscreen())) await setRec(undefined);
});
// Fechar a aba gravada encerra e envia o que já foi capturado.
chrome.tabs.onRemoved.addListener(async (tabId) => {
  const rec = await getRec();
  if (rec && rec.tabId === tabId && (rec.status === "recording" || rec.status === "paused")) {
    await handle({ to: "background", type: "stop" }, {} as chrome.runtime.MessageSender);
  }
});
