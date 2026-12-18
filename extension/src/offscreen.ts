// Documento offscreen: captura a aba (tabCapture), mistura o microfone e grava em webm/opus.
// Plano pago: manda o áudio em trechos de ~5 s enquanto grava (notas ao vivo, src/live.ts).
// Plano Grátis (ou sem rede no começo): grava tudo e envia no fim, como antes.
// Nos dois casos a gravação inteira fica aqui também: se o envio ao vivo falhar, ela vai inteira no fim.
// Pausa (#180): um ping a cada minuto sem trecho segura a reunião ao vivo aberta; se ela vai inteira no fim,
// a reunião parcial é apagada depois, para não ficarem duas.
import type { ResultadoDescarte } from "./descartar";
import { uploadMeeting } from "./api";
import { enviarComEspera } from "./adiado";
import { LiveUploader, enviarInteira, type LiveLost } from "./live";
import { SELO_A_CADA_MS } from "./selo";
import { ENVIAR_NIVEL_A_CADA_MS, LimitadorNivel } from "./medidor";
import { abrirMicrofone } from "./microfone";
import { apagarGuardada, guardar, guardarTrecho, guardaTrechos, GUARDAR_TRECHOS_MS, lerGuardada } from "./guardada";
import { DetectorSilencio, MEDIR_A_CADA_MS, nivelRms } from "./silencio";
import type { MeetingType, Msg } from "./types";
import { turnosValidos, type Turno } from "./turnos";

const TRECHO_AO_VIVO_MS = 5_000;
const BATIDA_MS = 30_000;

let recorder: MediaRecorder | null = null;
let ctx: AudioContext | null = null;
let streams: MediaStream[] = [];
let chunks: Blob[] = [];
let live: LiveUploader | null = null;
// Sinal de vida da reunião ao vivo (o LiveUploader decide se precisa mesmo mandar o ping).
let batida: ReturnType<typeof setInterval> | null = null;
// Tempo gravado (sem pausas), para o startMs de cada trecho.
let gravadoMs = 0;
let desde = 0;
let fimUltimoTrecho = 0;

const send = (m: Msg) => chrome.runtime.sendMessage(m).catch(() => {});

// Aviso de gravação sem som (#195): mede o nível da mistura a cada segundo, sem guardar nada.
const detector = new DetectorSilencio();
let medidor: ReturnType<typeof setInterval> | null = null;
let semSom = false;
function avisarSemSom(v: boolean) {
  if (v === semSom) return;
  semSom = v;
  send({ to: "background", type: "sem-som", semSom: v });
}
function medirSom(analisador: AnalyserNode) {
  const amostras = new Float32Array(analisador.fftSize);
  detector.reiniciar();
  medidor = setInterval(() => {
    if (recorder?.state !== "recording") return;
    analisador.getFloatTimeDomainData(amostras);
    avisarSemSom(detector.medir(nivelRms(amostras), Date.now()));
  }, MEDIR_A_CADA_MS);
}
// Medidor de volume na pílula (#253): o mesmo analisador, num relógio à parte, sem mexer no aviso de sem som.
const limitador = new LimitadorNivel();
let medidorVolume: ReturnType<typeof setInterval> | null = null;
function medirVolume(analisador: AnalyserNode) {
  const amostras = new Float32Array(analisador.fftSize);
  limitador.reiniciar();
  medidorVolume = setInterval(() => {
    if (recorder?.state !== "recording" || !limitador.pode(Date.now())) return; // pausada: o medidor fica parado
    analisador.getFloatTimeDomainData(amostras);
    send({ to: "background", type: "nivel", nivel: nivelRms(amostras) });
  }, ENVIAR_NIVEL_A_CADA_MS);
}
function pararMedidor() {
  if (medidor) clearInterval(medidor);
  medidor = null;
  if (medidorVolume) clearInterval(medidorVolume);
  medidorVolume = null;
  semSom = false;
}
// Selo do ícone com o tempo gravado (#269): o service worker pode dormir, então o offscreen o acorda.
let selo: ReturnType<typeof setInterval> | null = null;
function pararSelo() {
  if (selo) clearInterval(selo);
  selo = null;
}
function pararBatida() {
  if (batida) clearInterval(batida);
  batida = null;
}

const agoraGravado = () => gravadoMs + (recorder?.state === "recording" ? Date.now() - desde : 0);

async function start(p: Extract<Msg, { to: "offscreen"; type: "start" }>) {
  void apagarGuardada(); // #417: uma gravação nova substitui a que não subiu
  const tab = await navigator.mediaDevices.getUserMedia({
    audio: { mandatory: { chromeMediaSource: "tab", chromeMediaSourceId: p.streamId } },
  } as MediaStreamConstraints);
  streams = [tab];
  ctx = new AudioContext();
  const dest = ctx.createMediaStreamDestination();
  const tabSrc = ctx.createMediaStreamSource(tab);
  tabSrc.connect(dest);
  tabSrc.connect(ctx.destination); // a aba continua tocando o som
  const analisador = ctx.createAnalyser();
  analisador.fftSize = 2048;
  tabSrc.connect(analisador);
  if (p.mic) {
    try {
      // Microfone escolhido no popup (#251); se ele sumiu, grava com o padrão e o popup avisa.
      const { stream: m, caiuNoPadrao } = await abrirMicrofone(p.micId, (c) => navigator.mediaDevices.getUserMedia(c));
      if (caiuNoPadrao) send({ to: "background", type: "microfone-padrao" });
      streams.push(m);
      const micSrc = ctx.createMediaStreamSource(m);
      micSrc.connect(dest); // microfone só vai pra gravação, não pro alto-falante
      micSrc.connect(analisador);
    } catch { /* sem permissão: segue só com a aba */ }
  }
  // Abre a reunião ao vivo antes do primeiro trecho (o seq 0 leva o cabeçalho do webm).
  live = await LiveUploader.start({ apiUrl: p.apiUrl, token: p.token }, p.title, p.meetingType);
  if (live) {
    const meetingId = live.meetingId;
    const up = live;
    batida = setInterval(() => void up.keepAlive(), BATIDA_MS);
    live.onLost = (l) => {
      if (l.reason === "encerrada") {
        pararBatida();
        // Parada no app web: o áudio já está lá. Encerra a gravação daqui. (Fechada por abandono, depois de
        // muito tempo sem internet, vem como "abandonada" e cai no else: a gravação segue e vai inteira, #430.)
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
  medirSom(analisador);
  pararSelo();
  selo = setInterval(() => send({ to: "background", type: "selo" }), SELO_A_CADA_MS);
  medirVolume(analisador);
  guardarAosPoucos(p.title, p.meetingType);
}

// #439: a cada 30 s, os trechos novos vão para o IndexedDB. Se o Chrome fechar no meio, o que foi gravado volta.
let guardando: ReturnType<typeof setInterval> | null = null;
let salvos = 0;
let proximoTrecho = 0;
function guardarAosPoucos(title: string, meetingType: MeetingType) {
  pararDeGuardar();
  salvos = 0; proximoTrecho = 0;
  guardando = setInterval(() => {
    if (!guardaTrechos(live) || chunks.length <= salvos) return;
    const novos = chunks.slice(salvos);
    salvos = chunks.length;
    const meta = { title, meetingType, gravadoMs: agoraGravado() };
    void guardarTrecho(proximoTrecho++, new Blob(novos, { type: "audio/webm" }), meta).catch(() => {});
  }, GUARDAR_TRECHOS_MS);
}
function pararDeGuardar() {
  if (guardando) clearInterval(guardando);
  guardando = null;
}

function pause() {
  if (recorder?.state === "recording") { gravadoMs += Date.now() - desde; recorder.pause(); }
  detector.reiniciar(); // o tempo pausado não conta como silêncio
  avisarSemSom(false);
}
function resume() {
  if (recorder?.state === "paused") { recorder.resume(); desde = Date.now(); }
}

function cleanup() {
  pararDeGuardar();
  pararMedidor();
  pararSelo();
  streams.forEach((s) => s.getTracks().forEach((t) => t.stop()));
  streams = [];
  ctx?.close().catch(() => {});
  ctx = null;
  recorder = null;
}

// Gravação que não conseguiu subir (API fora, sessão expirada): fica aqui até dar certo ou a pessoa descartar.
// A reunião ao vivo parcial (se o ao vivo falhou) vai junto: o ping segue enquanto a gravação está pendente,
// e ela só é apagada depois que a inteira subir (#180). Descartar a pendente fecha o offscreen e o ping para:
// o servidor fecha a parcial em 15 min e ela é transcrita, então o áudio não se perde.
let pendente: { blob: Blob; title: string; meetingType: MeetingType; parcial: LiveUploader | null; falantes?: Turno[] } | null = null;

async function enviar(blob: Blob, title: string, meetingType: MeetingType, token: string | null, apiUrl: string,
                      parcial: LiveUploader | null, falantes?: Turno[]) {
  if (blob.size === 0) { send({ to: "background", type: "upload-error", error: "A gravação ficou vazia." }); return; }
  pendente = { blob, title, meetingType, parcial, falantes };
  soltarArquivo();
  await guardar({ blob, title, meetingType, falantes }).catch(() => {}); // #417: sobrevive ao Chrome fechar
  try {
    // 429 (limite de envios): espera o Retry-After e tenta de novo, no máximo 3 vezes (#185).
    // Depois que a inteira sobe, a reunião ao vivo parcial (se houver) é apagada (#180).
    const { id } = await enviarInteira(() => enviarComEspera(
      () => uploadMeeting(
        blob, { title, type: meetingType, token, apiUrl, speakers: falantes },
        (loaded, total) => send({ to: "background", type: "upload-progress", loaded, total }),
      ),
      { onAdiado: (until, attempt) => send({ to: "background", type: "upload-delayed", until, attempt }) },
    ), parcial, token);
    pararBatida();
    pendente = null;
    await apagarGuardada();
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

// #471: o content script guarda quem falou a cada 2 s e uma última vez quando a gravação para. Espera um
// instante por essa última, que sai ao mesmo tempo que o pedido de parar chega aqui.
const ESPERA_FALANTES_MS = 500;
async function falantesDoFim(): Promise<Turno[]> {
  await new Promise((ok) => setTimeout(ok, ESPERA_FALANTES_MS));
  return lerFalantes();
}
/** Quem falou, pelo background (o offscreen não tem chrome.storage). Sem resposta, vai sem nomes. */
async function lerFalantes(): Promise<Turno[]> {
  const r = await chrome.runtime.sendMessage({ to: "background", type: "falantes" } satisfies Msg).catch(() => undefined);
  return turnosValidos((r as { falantes?: unknown } | undefined)?.falantes);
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
    const falantes = await falantesDoFim();
    if (l && !l.lost) {
      l.onProgress = (acked, total) => send({ to: "background", type: "upload-progress", loaded: acked, total });
      l.onLost = () => {}; // aqui quem decide é o catch abaixo
      try {
        const { id } = await l.finish(undefined, falantes);
        pararBatida();
        send({ to: "background", type: "upload-done", meetingId: id });
        return;
      } catch {
        // Encerrada no app enquanto terminava de enviar: o áudio já está lá, não manda de novo.
        if ((l.lost as LiveLost | null)?.reason === "encerrada") {
          pararBatida();
          send({ to: "background", type: "upload-done", meetingId: l.meetingId });
          return;
        }
        /* senão, cai para o envio da gravação inteira */
      }
    }
    await enviar(blob, p.title, p.meetingType, p.token, p.apiUrl, l, falantes);
  };
  if (r.state !== "inactive") r.stop(); else r.onstop(new Event("stop"));
}

// Descartar (#357): para sem enviar nada, solta o áudio e apaga a parcial ao vivo no servidor.
async function descartar(token: string | null): Promise<ResultadoDescarte> {
  const r = recorder;
  if (r) {
    r.ondataavailable = null; // o último trecho não vai para a fila nem para o ao vivo
    r.onstop = null;
    if (r.state !== "inactive") r.stop();
  }
  chunks = [];
  cleanup();
  pararBatida();
  soltarArquivo();
  pendente = null;
  await apagarGuardada();
  const l = live;
  live = null;
  if (!l) return { ok: true, aoVivo: false, apagouAoVivo: false };
  l.onLost = () => {};
  return { ok: true, aoVivo: true, apagouAoVivo: await l.discard(token) };
}

// "Tentar de novo". Num offscreen novo (o Chrome reabriu), a gravação vem do IndexedDB, sem a parcial ao vivo,
// que o servidor já fechou sozinho (#417).
async function reenviar(token: string | null, apiUrl: string): Promise<boolean> {
  if (!pendente) {
    const g = await lerGuardada().catch(() => undefined);
    if (!g) return false;
    // Os trechos de antes do Chrome fechar (#439) não trazem quem falou: vem do que o content script guardou.
    pendente = { ...g, parcial: null, falantes: g.falantes ?? await lerFalantes() };
  }
  pendente.parcial?.trocarToken(token); // os próximos pings usam o login novo (#202)
  void enviar(pendente.blob, pendente.title, pendente.meetingType, token, apiUrl, pendente.parcial, pendente.falantes);
  return true;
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
    case "discard":
      descartar(m.token).then(respond, () => respond({ ok: false, aoVivo: false, apagouAoVivo: false }));
      return true;
    case "retry":
      reenviar(m.token, m.apiUrl).then((ok) => respond({ ok }), () => respond({ ok: false }));
      return true;
  }
  return false;
});
