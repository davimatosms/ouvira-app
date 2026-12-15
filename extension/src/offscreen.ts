// Documento offscreen: captura a aba (tabCapture), mistura o microfone e grava em webm/opus.
import { uploadMeeting } from "./api";
import type { MeetingType, Msg } from "./types";

let recorder: MediaRecorder | null = null;
let ctx: AudioContext | null = null;
let streams: MediaStream[] = [];
let chunks: Blob[] = [];

const send = (m: Msg) => chrome.runtime.sendMessage(m).catch(() => {});

async function start(streamId: string, mic: boolean) {
  const tab = await navigator.mediaDevices.getUserMedia({
    audio: { mandatory: { chromeMediaSource: "tab", chromeMediaSourceId: streamId } },
  } as MediaStreamConstraints);
  streams = [tab];
  ctx = new AudioContext();
  const dest = ctx.createMediaStreamDestination();
  const tabSrc = ctx.createMediaStreamSource(tab);
  tabSrc.connect(dest);
  tabSrc.connect(ctx.destination); // a aba continua tocando o som
  if (mic) {
    try {
      const m = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } });
      streams.push(m);
      ctx.createMediaStreamSource(m).connect(dest); // microfone só vai pra gravação, não pro alto-falante
    } catch { /* sem permissão: segue só com a aba */ }
  }
  const mimeType = MediaRecorder.isTypeSupported("audio/webm;codecs=opus") ? "audio/webm;codecs=opus" : "audio/webm";
  chunks = [];
  recorder = new MediaRecorder(dest.stream, { mimeType, audioBitsPerSecond: 64000 });
  recorder.ondataavailable = (e) => e.data.size && chunks.push(e.data);
  recorder.start(1000);
}

function cleanup() {
  streams.forEach((s) => s.getTracks().forEach((t) => t.stop()));
  streams = [];
  ctx?.close().catch(() => {});
  ctx = null;
  recorder = null;
}

// Gravação que não conseguiu subir (API fora, sessão expirada): fica aqui até dar certo ou a pessoa descartar.
let pendente: { blob: Blob; title: string; meetingType: MeetingType } | null = null;

async function enviar(blob: Blob, title: string, meetingType: MeetingType, token: string | null, apiUrl: string) {
  pendente = { blob, title, meetingType };
  try {
    const { id } = await uploadMeeting(
      blob, { title, type: meetingType, token, apiUrl },
      (loaded, total) => send({ to: "background", type: "upload-progress", loaded, total }),
    );
    pendente = null;
    send({ to: "background", type: "upload-done", meetingId: id });
  } catch (e) {
    send({ to: "background", type: "upload-error", error: e instanceof Error ? e.message : "O envio falhou.", retryable: true });
  }
}

function stop(p: Extract<Msg, { to: "offscreen"; type: "stop" }>) {
  const r = recorder;
  if (!r) { send({ to: "background", type: "upload-error", error: "Nenhuma gravação ativa." }); return; }
  r.onstop = async () => {
    const blob = new Blob(chunks, { type: "audio/webm" });
    chunks = [];
    cleanup();
    if (blob.size === 0) { send({ to: "background", type: "upload-error", error: "A gravação ficou vazia." }); return; }
    await enviar(blob, p.title, p.meetingType, p.token, p.apiUrl);
  };
  if (r.state !== "inactive") r.stop(); else r.onstop(new Event("stop"));
}

chrome.runtime.onMessage.addListener((m: Msg, _s, respond) => {
  if (m?.to !== "offscreen") return false;
  switch (m.type) {
    case "start":
      start(m.streamId, m.mic).then(() => respond({ ok: true }), (e) => { cleanup(); respond({ ok: false, error: String(e?.message ?? e) }); });
      return true;
    case "pause": recorder?.pause(); respond({ ok: true }); return false;
    case "resume": recorder?.resume(); respond({ ok: true }); return false;
    case "stop": stop(m); respond({ ok: true }); return false;
    case "retry":
      if (!pendente) { respond({ ok: false }); return false; }
      void enviar(pendente.blob, pendente.title, pendente.meetingType, m.token, m.apiUrl);
      respond({ ok: true });
      return false;
  }
  return false;
});
