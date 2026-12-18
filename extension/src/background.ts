// Service worker: guarda o estado da gravação e coordena o documento offscreen (MediaRecorder).
import type { ResultadoDescarte } from "./descartar";
import { ABRIR_CONSENT_MS, decidirAtalho, decidirPausa, detectPlatform, tituloReuniao, type Avisado } from "./atalho";
import { getUsage, renovarSessao, startEmailLogin } from "./api";
import { config } from "./config";
import { MSG_REMETENTE_RECUSADO, remetentePermitido } from "./remetente";
import { CHAVE_ULTIMA_REUNIAO } from "./pronta";
import { aoAtualizar, aoReabrir, apagarGuardada, capturaPerdidaOuGuardada, lerMeta, temGuardada } from "./guardada";
import { textoDoSelo } from "./selo";
import { CHAVE_MICROFONE } from "./microfone";
import { CHAVE_FALANTES, turnosValidos } from "./turnos";
import { aposPausaRecusada, reenvioNaoComecou, respondeuOk } from "./captura-perdida";
import { outraConta } from "./dono";
import { cotaRestanteMs, elapsedMs, type Auth, type LoginPendente, type Msg, type RecState } from "./types";

const getRec = async () => (await chrome.storage.local.get("rec")).rec as RecState | undefined;
const setRec = async (s: RecState | undefined) => {
  if (s) await chrome.storage.local.set({ rec: s }); else await chrome.storage.local.remove("rec");
  await atualizarSelo(s);
};
// O ícone mostra os minutos gravados ("12m") ou "II" na pausa (#269). Além de cada mudança do estado,
// o offscreen manda "selo" a cada 15 s enquanto grava, porque o service worker pode dormir.
async function atualizarSelo(s: RecState | undefined) {
  await chrome.action.setBadgeText({ text: textoDoSelo(s) });
  await chrome.action.setBadgeBackgroundColor({ color: "#DC2626" });
}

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

type Inicio = Extract<Msg, { to: "background"; type: "start" }>;

async function iniciar(rec: RecState | undefined, m: Inicio): Promise<{ ok: boolean; error?: string }> {
  if (rec && (rec.status === "recording" || rec.status === "paused" || rec.status === "uploading")) {
    return { ok: false, error: "Já existe uma gravação em andamento." };
  }
  await ensureOffscreen();
  await renovarSessao(); // a gravação pode durar horas: começa com o token mais novo (#230)
  const auth = (await chrome.storage.local.get("auth")).auth as Auth | undefined;
  const token = auth?.token ?? null;
  // #471: quem falou na gravação anterior não vale para esta.
  await chrome.storage.local.remove(CHAVE_FALANTES);
  // O estado nasce antes do offscreen abrir a reunião ao vivo, para o "live-on" ter onde gravar.
  await setRec({
    status: "recording", tabId: m.tabId, platform: m.platform, title: m.title, type: m.meetingType,
    startedAt: Date.now(), accumulatedMs: 0, progress: 0, uploadedBytes: 0, totalBytes: 0,
    conta: auth?.user?.email,
  });
  // Microfone escolhido no popup (#251); vale também para o atalho de teclado.
  const micId = m.mic ? ((await chrome.storage.local.get(CHAVE_MICROFONE))[CHAVE_MICROFONE] as string | undefined) || undefined : undefined;
  // #373: se a mensagem falhar, vale como "não deu para capturar" e o estado não fica preso em "gravando".
  const r = await toOffscreen({
    to: "offscreen", type: "start", streamId: m.streamId, mic: m.mic, micId, token, apiUrl: config.apiUrl,
    title: m.title, meetingType: m.meetingType,
  }).catch(() => undefined);
  if (!r?.ok) { await setRec(undefined); await closeOffscreen(); return { ok: false, error: r?.error ?? "Não foi possível capturar o áudio." }; }
  // O tempo conta a partir de quando o MediaRecorder começou (abrir a reunião ao vivo leva um instante).
  const atual = await getRec();
  if (atual?.status === "recording") await setRec({ ...atual, startedAt: Date.now() });
  void lerCota();
  return { ok: true };
}

/** #215: lê o uso do mês para a pílula avisar perto do fim da cota. Só avisa: nunca bloqueia a gravação. */
async function lerCota() {
  const cotaMs = cotaRestanteMs(await getUsage().catch(() => null));
  if (cotaMs === undefined) return;
  const atual = await getRec();
  if (atual && (atual.status === "recording" || atual.status === "paused")) await setRec({ ...atual, cotaMs });
}

async function handle(m: Msg, sender: chrome.runtime.MessageSender): Promise<unknown> {
  if (m.to !== "background") return;
  const rec = await getRec();
  switch (m.type) {
    case "whoami": return { tabId: sender.tab?.id ?? null };
    // #471: o offscreen não tem chrome.storage; pede aqui quem falou, que o content script guardou.
    case "falantes": return { falantes: turnosValidos((await chrome.storage.local.get(CHAVE_FALANTES))[CHAVE_FALANTES]) };
    case "microfone-padrao":
      // O microfone guardado sumiu: a gravação seguiu com o padrão. Volta a escolha pro padrão e o popup avisa.
      await chrome.storage.local.set({ [CHAVE_MICROFONE]: "", microfoneSumiu: true });
      return;
    case "email-start": {
      // Pede o código aqui, não no popup: a janela da verificação anti-robô fecha o popup.
      const set = (p: LoginPendente) => chrome.storage.local.set({ loginPendente: p });
      await set({ email: m.email, sentAt: 0, pedidoEm: Date.now() });
      try {
        await startEmailLogin(m.email);
      } catch (e) {
        // #428: o erro fica guardado para o popup que abrir depois do captcha (o que pediu já fechou).
        await set({ email: m.email, sentAt: 0, erro: (e as Error).message });
        return { ok: false, error: (e as Error).message };
      }
      await set({ email: m.email, sentAt: Date.now() });
      return { ok: true };
    }
    case "start":
      return iniciar(rec, m);
    case "pause":
      if (rec?.status === "recording") {
        if (!(await respondeuOk(toOffscreen({ to: "offscreen", type: "pause" })))) return pausaRecusada(rec);
        await setRec({ ...rec, status: "paused", accumulatedMs: elapsedMs(rec) });
      }
      return;
    case "resume":
      if (rec?.status === "paused") {
        if (!(await respondeuOk(toOffscreen({ to: "offscreen", type: "resume" })))) return pausaRecusada(rec);
        await setRec({ ...rec, status: "recording", startedAt: Date.now() });
      }
      return;
    case "stop": {
      if (!rec || (rec.status !== "recording" && rec.status !== "paused")) return;
      const token = ((await chrome.storage.local.get("auth")).auth as { token: string } | undefined)?.token ?? null;
      // #373: sem o offscreen (ou sem resposta dele) não há o que enviar: erro, em vez de "enviando" para sempre.
      if (!(await hasOffscreen())) { await setRec(await perdida(rec)); return; }
      await setRec({ ...rec, status: "uploading", accumulatedMs: elapsedMs(rec), progress: 0, semSom: false });
      const parou = await respondeuOk(toOffscreen({ to: "offscreen", type: "stop", token, title: rec.title, meetingType: rec.type, apiUrl: config.apiUrl }));
      if (!parou) {
        const atual = await getRec();
        await closeOffscreen(); // antes de ler o IndexedDB: nenhum trecho chega depois
        if (atual?.status === "uploading") await setRec(await perdida(atual));
      }
      return;
    }
    case "upload-progress":
      if (rec?.status === "uploading") {
        await setRec({ ...rec, progress: m.total ? m.loaded / m.total : 0, uploadedBytes: m.loaded, totalBytes: m.total, adiadoAte: undefined });
      }
      return;
    case "upload-done":
      if (rec) await setRec({ ...rec, status: "done", progress: 1, meetingId: m.meetingId, accumulatedMs: elapsedMs(rec) });
      await chrome.storage.local.set({ [CHAVE_ULTIMA_REUNIAO]: m.meetingId }); // o popup acompanha até ficar pronta (#252)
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
    case "selo":
      await atualizarSelo(rec);
      return;
    case "nivel":
      // Repassa o nível à pílula da aba gravada; com a gravação pausada, o medidor fica parado.
      if (rec?.status === "recording") chrome.tabs.sendMessage(rec.tabId, { to: "content", type: "nivel", nivel: m.nivel }).catch(() => {});
      return;
    case "sem-som":
      if (rec && (rec.status === "recording" || rec.status === "paused")) await setRec({ ...rec, semSom: m.semSom });
      return;
    case "live-off":
      if (rec) await setRec({ ...rec, live: false, liveError: m.error });
      return;
    case "retry-upload": {
      if (rec?.status !== "error" || !rec.retryable) return { ok: false };
      // #432: com outra conta logada, o áudio iria para o perfil errado.
      if (outraConta(rec, (await chrome.storage.local.get("auth")).auth as Auth | undefined)) return { ok: false };
      // #417: o Chrome reabriu (ou a extensão atualizou): o áudio vem do IndexedDB num offscreen novo.
      if (!(await hasOffscreen())) {
        if (!(await temGuardada())) return { ok: false };
        await ensureOffscreen();
      }
      const token = ((await chrome.storage.local.get("auth")).auth as { token: string } | undefined)?.token ?? null;
      await setRec({ ...rec, status: "uploading", progress: 0, uploadedBytes: 0, totalBytes: 0, error: undefined, retryable: false, downloadUrl: undefined });
      // #415: sem o ok do offscreen, o envio não começou e a tela "Salvando" não pode ficar presa.
      const resposta = await toOffscreen({ to: "offscreen", type: "retry", token, apiUrl: config.apiUrl }).catch(() => undefined);
      if (resposta?.ok) return { ok: true };
      const atual = await getRec();
      if (atual?.status === "uploading") await setRec(reenvioNaoComecou(rec, resposta));
      return { ok: false };
    }
    case "discard": {
      // #357: só gravando ou pausada, e só pelo popup (o remetente.ts recusa a aba).
      if (!rec || (rec.status !== "recording" && rec.status !== "paused")) return { ok: false, aoVivo: false, apagouAoVivo: false };
      const token = ((await chrome.storage.local.get("auth")).auth as { token: string } | undefined)?.token ?? null;
      // Sem o offscreen não há o que parar; só a parcial ao vivo, se houver, fica sem confirmação.
      const r: ResultadoDescarte = !(await hasOffscreen())
        ? { ok: true, aoVivo: !!rec.live, apagouAoVivo: false }
        : ((await toOffscreen({ to: "offscreen", type: "discard", token }).catch(() => undefined)) as ResultadoDescarte | undefined)
          ?? { ok: false, aoVivo: false, apagouAoVivo: false };
      if (r.ok) {
        await setRec(undefined);
        await closeOffscreen();
      }
      return r;
    }
    case "dismiss":
      await setRec(undefined);
      await apagarGuardada(); // #417
      await closeOffscreen(); // descarta a gravação que não subiu, se houver
      return;
  }
}

/** #446: a captura se perdeu com o Chrome aberto. Com trechos guardados (#439), dá para enviar o que foi gravado. */
const perdida = async (rec: RecState) => capturaPerdidaOuGuardada(rec, await temGuardada(), (await lerMeta())?.gravadoMs);

/** #426: pausa ou retomada sem resposta. Sem o offscreen, a gravação se perdeu: avisa agora. */
async function pausaRecusada(rec: RecState) {
  if (!aposPausaRecusada(rec, await hasOffscreen())) return { ok: false, error: "Não foi possível pausar ou retomar a gravação. Tente de novo." };
  const novo = await perdida(rec);
  await setRec(novo);
  return { ok: false, error: novo.error };
}

async function closeOffscreen() {
  if (await hasOffscreen()) await chrome.offscreen.closeDocument();
}

chrome.runtime.onMessage.addListener((m: Msg, sender, sendResponse) => {
  if (m?.to !== "background") return false;
  // #308: só o remetente esperado (offscreen, popup ou a pílula da aba gravada) mexe no estado.
  getRec().then((rec) => {
    const gravando = rec && (rec.status === "recording" || rec.status === "paused") ? rec.tabId : undefined;
    if (!remetentePermitido(m, sender, { extensionId: chrome.runtime.id, tabGravada: gravando })) {
      return { ok: false, error: MSG_REMETENTE_RECUSADO };
    }
    return handle(m, sender);
  }).then(sendResponse, (e) => sendResponse({ ok: false, error: String(e) }));
  return true;
});

// Se o navegador reiniciar no meio de uma gravação, o estado fica órfão: limpa. Uma gravação guardada que não
// subiu continua com "Tentar de novo" (#417).
chrome.runtime.onStartup.addListener(async () => {
  const rec = await getRec();
  if (rec && !(await hasOffscreen())) await setRec(aoReabrir(rec, await temGuardada(), (await lerMeta())?.gravadoMs));
  await chrome.storage.local.remove("avisado"); // os ids das abas mudam quando o Chrome reinicia
});

// #423: a atualização da extensão fecha o offscreen sem passar pelo onStartup.
chrome.runtime.onInstalled.addListener(async ({ reason }) => {
  if (reason !== "update") return;
  const rec = await getRec();
  if (rec && !(await hasOffscreen())) await setRec(aoAtualizar(rec, await temGuardada(), Date.now(), (await lerMeta())?.gravadoMs));
});

// Atalho de teclado (#194, padrão Alt+Shift+O): começa ou para a gravação sem abrir o popup.
// O comando dá ao service worker o mesmo acesso à aba que o clique no ícone (activeTab).
const abrirPopup = () => chrome.action.openPopup().then(() => true, () => false);
async function seloDeAviso() {
  await chrome.action.setBadgeBackgroundColor({ color: "#B45309" });
  await chrome.action.setBadgeText({ text: "!" });
  setTimeout(async () => { await setRec(await getRec()); }, 3000); // volta o selo de antes (o tempo gravado ou nada)
}
chrome.commands.onCommand.addListener(async (comando, tab) => {
  if (comando === "pausar") {
    // #309: mesmas mensagens do popup e da pílula. Sem gravação, só o selo "!" por 3 s.
    const acao = decidirPausa(await getRec());
    if (acao === "nada") return seloDeAviso();
    return void handle({ to: "background", type: acao }, {} as chrome.runtime.MessageSender);
  }
  if (comando !== "gravar") return;
  const { auth, avisado } = await chrome.storage.local.get(["auth", "avisado"]);
  const rec = await getRec();
  const acao = decidirAtalho({ rec, logado: !!auth, tab, avisado: avisado as Avisado | undefined });
  if (acao === "parar") return void handle({ to: "background", type: "stop" }, {} as chrome.runtime.MessageSender);
  if (acao === "popup") { if (!(await abrirPopup())) await seloDeAviso(); return; }
  if (acao === "aba-invalida") return seloDeAviso();
  if (acao === "consentimento") {
    // O popup abre na tela "Avise os participantes". Se o Chrome não deixar abrir daqui, o selo avisa
    // e o próximo clique no ícone cai nessa tela.
    await chrome.storage.local.set({ abrirConsent: Date.now() + ABRIR_CONSENT_MS });
    if (!(await abrirPopup())) await seloDeAviso();
    return;
  }
  // Já avisou nesta reunião: mesmo fluxo do botão Gravar do popup, com o tipo e o microfone de antes.
  const a = avisado as Avisado;
  try {
    const streamId = await new Promise<string>((ok, no) => chrome.tabCapture.getMediaStreamId({ targetTabId: tab!.id! },
      (id) => (chrome.runtime.lastError || !id ? no(new Error(chrome.runtime.lastError?.message)) : ok(id))));
    const r = await iniciar(rec, {
      to: "background", type: "start", streamId, tabId: tab!.id!, platform: detectPlatform(tab!.url!).name,
      title: tituloReuniao(a.meetingType), meetingType: a.meetingType, mic: a.mic,
    });
    if (!r.ok) await seloDeAviso();
  } catch { await seloDeAviso(); }
});
// Fechar a aba gravada encerra e envia o que já foi capturado.
chrome.tabs.onRemoved.addListener(async (tabId) => {
  const { avisado } = await chrome.storage.local.get("avisado");
  if ((avisado as Avisado | undefined)?.tabId === tabId) await chrome.storage.local.remove("avisado");
  const rec = await getRec();
  if (rec && rec.tabId === tabId && (rec.status === "recording" || rec.status === "paused")) {
    await handle({ to: "background", type: "stop" }, {} as chrome.runtime.MessageSender);
  }
});
