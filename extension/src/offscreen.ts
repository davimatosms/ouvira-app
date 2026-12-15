// Documento offscreen: captura a aba (tabCapture), mistura o microfone e grava em webm/opus.
// Plano pago: manda o áudio em trechos de ~5 s enquanto grava (notas ao vivo, src/live.ts).
// Plano Grátis (ou sem rede no começo): grava tudo e envia no fim, como antes.
// Nos dois casos a gravação inteira fica aqui também: se o envio ao vivo falhar, ela vai inteira no fim.
import { uploadMeeting } from "./api";
import { enviarComEspera } from "./adiado";
import { LiveUploader, type LiveLost } from "./live";
import type { MeetingType, Msg } from "./types";

const TRECHO_AO_VIVO_MS = 5_000;

let recorder: MediaRecorder | null = null;
let ctx: AudioContext | null = null;
let streams: MediaStream[] = [];
let chunks: Blob[] = [];
let live: LiveUploader | null = null;
// Tempo gravado (sem pausas), para o startMs de cada trecho.
let gravadoMs = 0;
let desde = 0;
let fimUltimoTrecho = 0;

const send = (m: Msg) => chrome.runtime.sendMessage(m).catch(() => {});
const agoraGravado = () => gravadoMs + (recorder?.state === "recording" ? Date.now() - desde : 0);

async function start(p: Extract<Msg, { to: "offscreen"; type: "start" }>) {
  const tab = await navigator.mediaDevices.getUserMedia({
    audio: { mandatory: { chromeMediaSource: "tab", chromeMediaSourceId: p.streamId } },
  } as MediaStreamConstraints);
  streams = [tab];
  ctx = new AudioContext();
  const dest = ctx.createMediaStreamDestination();
  const tabSrc = ctx.createMediaStreamSource(tab);
  tabSrc.connect(dest);
  tabSrc.connect(ctx.destination); // a aba continua tocando o som
  if (p.mic) {
    try {
      const m = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } });
      streams.push(m);
      ctx.createMediaStreamSource(m).connect(dest); // microfone só vai pra gravação, não pro alto-falante
    } catch { /* sem permissão: segue só com a aba */ }
  }
  // Abre a reunião ao vivo antes do primeiro trecho (o seq 0 leva o cabeçalho do webm).
  live = await LiveUploader.start({ apiUrl: p.apiUrl, token: p.token }, p.title);
  if (live) {
    const meetingId = live.meetingId;
    live.onLost = (l) => {
      if (l.reason === "encerrada") {
        // Parada no app web (ou abandonada pelo servidor): o áudio já está lá. Encerra a gravação daqui.
        recorder?.stop();
        cleanup();
        chunks = [];
        send({ to: "background", type: "upload-done", meetingId });
      } else {
        // Continua gravando aqui e manda tudo no fim, do jeito antigo.
        send({ to: "background", type: "live-off", error: l.message });
      }
    };
    send({ to: "background", type: "live-on", meetingId });
  }
  const mimeType = MediaRecorder.isTypeSupported("audio/webm;codecs=opus") ? "audio/webm;codecs=opus" : "audio/webm";
  chunks = [];
  gravadoMs = 0; fimUltimoTrecho = 0;
  recorder = new MediaRecorder(dest.stream, { mimeType, audioBitsPerSecond: 64000 });
  recorder.ondataavailable = (e) => {
    if (!e.data.size) return;
    chunks.push(e.data);
    const inicio = fimUltimoTrecho;
    fimUltimoTrecho = agoraGravado();
    live?.push(e.data, inicio);
  };
  recorder.start(live ? TRECHO_AO_VIVO_MS : 1000);
  desde = Date.now();
}

function pause() {
  if (recorder?.state === "recording") { gravadoMs += Date.now() - desde; recorder.pause(); }
}
function resume() {
  if (recorder?.state === "paused") { recorder.resume(); desde = Date.now(); }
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
  if (blob.size === 0) { send({ to: "background", type: "upload-error", error: "A gravação ficou vazia." }); return; }
  pendente = { blob, title, meetingType };
  soltarArquivo();
  try {
    // 429 (limite de envios): espera o Retry-After e tenta de novo, no máximo 3 vezes (#185).
    const { id } = await enviarComEspera(
      () => uploadMeeting(
        blob, { title, type: meetingType, token, apiUrl },
        (loaded, total) => send({ to: "background", type: "upload-progress", loaded, total }),
      ),
      { onAdiado: (until, attempt) => send({ to: "background", type: "upload-delayed", until, attempt }) },
    );
    pendente = null;
    send({ to: "background", type: "upload-done", meetingId: id });
  } catch (e) {
    // A gravação continua aqui: "Tentar de novo" reenvia, e o endereço deixa a pessoa baixar o arquivo.
    arquivo = URL.createObjectURL(blob);
    send({ to: "background", type: "upload-error", error: e instanceof Error ? e.message : "O envio falhou.", retryable: true, downloadUrl: arquivo });
  }
}

/** Endereço blob: da gravação para o botão "Baixar o arquivo" do popup (mesma origem da extensão). */
let arquivo: string | null = null;
function soltarArquivo() {
  if (arquivo) URL.revokeObjectURL(arquivo);
  arquivo = null;
}

function stop(p: Extract<Msg, { to: "offscreen"; type: "stop" }>) {
  const r = recorder;
  if (!r) { send({ to: "background", type: "upload-error", error: "Nenhuma gravação ativa." }); return; }
  r.onstop = async () => {
    const blob = new Blob(chunks, { type: "audio/webm" });
    chunks = [];
    cleanup();
    const l = live;
    live = null;
    if (l && !l.lost) {
      l.onProgress = (acked, total) => send({ to: "background", type: "upload-progress", loaded: acked, total });
      l.onLost = () => {}; // aqui quem decide é o catch abaixo
      try {
        send({ to: "background", type: "upload-done", meetingId: (await l.finish()).id });
        return;
      } catch {
        // Encerrada no app enquanto terminava de enviar: o áudio já está lá, não manda de novo.
        if ((l.lost as LiveLost | null)?.reason === "encerrada") { send({ to: "background", type: "upload-done", meetingId: l.meetingId }); return; }
        /* senão, cai para o envio da gravação inteira */
      }
    }
    await enviar(blob, p.title, p.meetingType, p.token, p.apiUrl);
  };
  if (r.state !== "inactive") r.stop(); else r.onstop(new Event("stop"));
}

chrome.runtime.onMessage.addListener((m: Msg, _s, respond) => {
  if (m?.to !== "offscreen") return false;
  switch (m.type) {
    case "start":
      start(m).then(() => respond({ ok: true }), (e) => { cleanup(); respond({ ok: false, error: String(e?.message ?? e) }); });
      return true;
    case "pause": pause(); respond({ ok: true }); return false;
    case "resume": resume(); respond({ ok: true }); return false;
    case "stop": stop(m); respond({ ok: true }); return false;
    case "retry":
      if (!pendente) { respond({ ok: false }); return false; }
      void enviar(pendente.blob, pendente.title, pendente.meetingType, m.token, m.apiUrl);
      respond({ ok: true });
      return false;
  }
  return false;
});
