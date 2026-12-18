import "@fontsource-variable/inter";
import "./popup.css";
import { chaveReuniao, PLATAFORMAS_DE_REUNIAO, teclaDoComando, tituloReuniao, type Avisado } from "./atalho";
import * as api from "./api";
import { barraEnvio, porcentagem } from "./barra-envio";
import { htmlDoUso } from "./uso";
import { reenviarAoEntrar } from "./ao-entrar";
import { msgOutraConta, outraConta } from "./dono";
import { contextoFeedback, erroDoFeedback, FEEDBACK_MAX, MSG_FEEDBACK_OBRIGADO } from "./feedback";
import { comoBaixar, lerGuardada, MSG_GUARDADA, temGuardada } from "./guardada";
import { faseDoLogin } from "./login-pendente";
import { DIGITOS_CODIGO, distribuirDigitos, UmaPorVez } from "./codigo";
import { acaoDoTique, ESPERA_REENVIO_MS, htmlDoReenvio, segundosParaReenviar } from "./reenvio";
import {
  aplicarChegadaDaLista, htmlBlocoRecentes, montarRecentes, podeEscreverPronto, type ItemRecente, type TelaRecentes,
} from "./recentes";
import { config, isDemo, mostrarGoogle } from "./config";
import { Acompanhamento, CHAVE_ULTIMA_REUNIAO, linkDaReuniao, type EstadoReuniao } from "./pronta";
import { rodapeEntrar } from "./legal";
import { focoParaRestaurar } from "./foco";
import {
  CHAVE_MICROFONE, conferirEscolha, listaConfiavel, MSG_MICROFONE_SUMIU, opcoesMicrofone, type OpcaoMicrofone,
} from "./microfone";
import { avatarSair, botaoComFoco, mostrarConfirmacao, perguntaSair, saidaBloqueada } from "./sair";
import { PERGUNTA_DESCARTAR, avisoContinua, avisoDoDescarte, focoDoDescarte, podeDescartar, type AvisoDescarte, type ResultadoDescarte } from "./descartar";
import { TITULO_MAX, normalizarTitulo, tituloSugerido } from "./titulo";
import { detectPlatform, fmtTime } from "./util";
import { elapsedMs, MEETING_TYPES, MSG_SEM_SOM, type Auth, type LoginPendente, type MeetingType, type Msg, type RecState, type Usage } from "./types";

const app = document.getElementById("app")!;
const MSG_CONSENT = "Oi! Vou gravar o áudio desta reunião com a Ouvira para gerar o resumo. Tudo bem?";
const GOOGLE_G = `<svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l3.66-2.84z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></svg>`;
const LOCK = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>`;
const VIDEO = `<svg width="20" height="20" viewBox="0 0 24 24" fill="#4A5A70" aria-hidden="true"><rect x="3" y="7" width="12" height="10" rx="2"/><path d="M16 11l5-3v8l-5-3z"/></svg>`;

type View = "auto" | "codigo" | "consent" | "erro-captura" | "feedback";
let view: View = "auto";
let auth: Auth | null = null;
let rec: RecState | undefined;
let usage: Usage | null = null;
let recentes: ItemRecente[] = []; // vazio enquanto carrega ou se falhar: a lista só não aparece
let email = "";
let meetingType: MeetingType = "geral";
let mic = false;
let microfones: OpcaoMicrofone[] = [{ id: "", nome: "Padrão do sistema" }];
let micId = ""; // "" = padrão do sistema (#251)
let micAviso = "";
let titulo: string | null = null; // null = a pessoa ainda não mexeu no campo
let formError = "";
let busy = false;
let resendAt = 0;
let tickTimer: number | undefined;
let captureError = "";
let sessaoExpirada = false;
let teclaPausar = ""; // atalho de pausar (#309), lido de chrome.commands ao abrir o popup
let confirmandoSaida = false; // confirmação de sair aberta pelo avatar (#268)
let focoSair: string | null = null; // botão da confirmação com o foco, para um render no meio não mudá-lo
let confirmandoDescarte = false; // confirmação de descartar a gravação (#357)
let focoDescarte: string | null = null;
let avisoDescarte: (AvisoDescarte & { meetingId?: string }) | null = null; // resultado: falha na tela Gravando, o resto na tela Pronto

const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]!);
const send = (m: Msg) => chrome.runtime.sendMessage(m) as Promise<any>;
const $ = <T extends HTMLElement>(sel: string) => document.querySelector(sel) as T | null;
const on = (sel: string, fn: (e: Event) => void, ev = "click") => $(sel)?.addEventListener(ev, fn);

async function activeTab() {
  const [t] = await chrome.tabs.query({ active: true, currentWindow: true });
  return t;
}
const sugestaoDeTitulo = (tab?: chrome.tabs.Tab) => tituloSugerido(tab?.title, tituloReuniao(meetingType));
const initials = (a: Auth) => (a.user.name ?? a.user.email).split(/[\s@.]+/).filter(Boolean).slice(0, 2).map((x) => x[0]!.toUpperCase()).join("");

function botaoAvatar(a: Auth) {
  const b = avatarSair(a.user.email, rec);
  return `<button class="avatar" id="avatar" title="${esc(b.title)}" aria-label="${esc(b.label)}" aria-haspopup="dialog" aria-expanded="${confirmandoSaida && !b.disabled}" ${b.disabled ? "disabled" : ""}>${esc(initials(a))}</button>`;
}
const caixaSair = (a: Auth) => `
<div class="sair" role="alertdialog" aria-labelledby="sair-pergunta">
  <p id="sair-pergunta">${esc(perguntaSair(a.user.email))}</p>
  <div class="row"><button class="btn sec md" id="sair-cancelar">Cancelar</button><button class="btn pri md" id="sair-confirmar">Sair</button></div>
</div>`;

const shell = (body: string, footer = "", logged = !!auth) => `
<header><span class="marca"><svg class="logo" viewBox="0 0 415.37 90" role="img" aria-label="Ouvira" fill="currentColor"><g><path d="M39.6 0.33A45 45 0 0 0 39.6 89.67Z" fill="var(--texto)"/><path d="M46.8 0.04A45 45 0 0 1 46.8 89.96L46.8 69.23A24.3 24.3 0 0 0 46.8 20.77Z" fill="var(--pri)"/><path d="M151.45 82.33Q141.88 82.33 134.33 77.88Q126.79 73.44 122.39 65.09Q118 56.74 118 45.02Q118 33.25 122.39 24.88Q126.79 16.51 134.33 12.06Q141.88 7.62 151.45 7.62Q160.97 7.62 168.51 12.06Q176.06 16.51 180.43 24.88Q184.8 33.25 184.8 45.02Q184.8 56.79 180.43 65.11Q176.06 73.44 168.51 77.88Q160.97 82.33 151.45 82.33ZM151.45 70.66Q160.33 70.66 166 64.06Q171.66 57.47 171.66 45.02Q171.66 32.52 166 25.91Q160.33 19.29 151.45 19.29Q142.51 19.29 136.8 25.91Q131.09 32.52 131.09 45.02Q131.09 57.42 136.8 64.04Q142.51 70.66 151.45 70.66ZM213.27 82.03Q204.82 82.03 199.69 76.66Q194.56 71.29 194.56 61.48L194.56 26.76L207.26 26.76L207.26 59.52Q207.26 64.99 210.12 68.12Q212.97 71.24 217.95 71.24Q223.03 71.24 226.3 67.97Q229.57 64.7 229.57 58.74L229.57 26.76L242.32 26.76L242.32 81.35L230.26 81.35L230.16 70.41Q225.28 82.03 213.27 82.03ZM269.27 81.35L248.96 26.76L262.53 26.76L272.5 56.45Q273.72 60.06 274.67 63.72Q275.62 67.39 276.55 71.1Q277.43 67.39 278.36 63.72Q279.28 60.06 280.5 56.45L290.42 26.76L303.89 26.76L283.48 81.35ZM310.49 81.35L310.49 26.76L323.18 26.76L323.18 81.35ZM316.83 19.05Q313.81 19.05 311.63 17.02Q309.46 14.99 309.46 12.06Q309.46 9.18 311.63 7.16Q313.81 5.13 316.83 5.13Q319.91 5.13 322.08 7.16Q324.26 9.18 324.26 12.06Q324.26 14.99 322.08 17.02Q319.91 19.05 316.83 19.05ZM334.66 81.35L334.66 26.76L346.96 26.76L346.96 35.89L347.55 35.89Q349.01 31.16 352.68 28.59Q356.34 26.03 361.03 26.03Q363.47 26.03 365.66 26.37L365.66 38.04Q364.88 37.84 363.12 37.62Q361.37 37.41 359.66 37.41Q354.34 37.41 350.85 40.7Q347.35 44 347.35 49.22L347.35 81.35ZM386.66 82.47Q381.49 82.47 377.34 80.59Q373.19 78.71 370.79 75.05Q368.4 71.39 368.4 66.02Q368.4 59.87 371.4 56.47Q374.41 53.08 379.17 51.54Q383.93 50 389.2 49.47Q396.33 48.68 399.5 48.02Q402.68 47.37 402.68 44.53L402.68 44.29Q402.68 40.29 400.24 38.06Q397.8 35.84 393.16 35.84Q388.37 35.84 385.54 37.94Q382.71 40.04 381.73 42.73L369.96 40.33Q372.36 33.11 378.63 29.59Q384.91 26.08 393.11 26.08Q396.97 26.08 400.9 26.98Q404.83 27.88 408.1 30.01Q411.37 32.13 413.37 35.77Q415.37 39.41 415.37 44.88L415.37 81.35L403.22 81.35L403.22 73.83L402.73 73.83Q400.92 77.35 396.97 79.91Q393.01 82.47 386.66 82.47ZM389.93 73.05Q395.79 73.05 399.28 69.68Q402.78 66.31 402.78 61.77L402.78 55.33Q401.9 56.01 399.65 56.52Q397.41 57.03 394.89 57.4Q392.38 57.77 390.72 58.01Q386.42 58.6 383.56 60.35Q380.7 62.11 380.7 65.87Q380.7 69.39 383.29 71.22Q385.88 73.05 389.93 73.05Z" fill="currentColor"/></g></svg></span>${logged && auth ? botaoAvatar(auth) : ""}</header>
${logged && auth && mostrarConfirmacao(confirmandoSaida, rec) ? caixaSair(auth) : ""}<main>${body}</main>${footer ? `<footer>${footer}</footer>` : ""}`;

// ---------------------------------------------------------------- telas
function telaEntrar() {
  app.innerHTML = shell(`
    <svg class="marca" viewBox="0 0 512 512" aria-hidden="true"><path d="M225.28 1.85A256 256 0 0 0 225.28 510.15Z" fill="var(--texto)"/><path d="M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z" fill="var(--pri)"/></svg>
    <h1 class="c">Conecte sua conta Ouvira</h1>
    ${sessaoExpirada ? `<p class="msg" role="status">${esc(api.MSG_SESSAO_EXPIRADA)}${rec?.status === "error" && rec.retryable ? " A gravação continua guardada aqui e vai depois que você entrar." : ""}</p>` : `<p class="c sec">Entre para gravar reuniões do Meet e do Teams e receber o resumo por e-mail.</p>`}
    ${mostrarGoogle(isDemo(), config.googleClientId) ? `<button class="btn goo" id="google">${GOOGLE_G}<span>Entrar com Google</span></button>
    <div class="ou">ou entre com seu e-mail</div>` : ""}
    <form id="f-email" class="row" style="flex-direction:column">
      <label class="f">E-mail<input type="email" id="email" required autocomplete="email" placeholder="voce@empresa.com" value="${esc(email)}"></label>
      <button class="btn pri" id="enviar-codigo" ${busy ? "disabled" : ""}>Enviar código</button>
    </form>
    ${formError ? `<p class="erro-msg" role="alert">${esc(formError)}</p>` : ""}
    ${isDemo() ? `<p class="c mudo">Modo demo: o código de verificação é 123456.</p>` : `<p class="c mudo">Sem bot na chamada. A gente só ouve a aba.</p>`}`,
    rodapeEntrar(config.appUrl), false);
  on("#google", async () => { await doLogin(() => api.loginWithGoogle()); });
  on("#f-email", async (e) => {
    e.preventDefault();
    email = ($("#email") as HTMLInputElement).value.trim();
    if (!email) return;
    busy = true; formError = ""; render();
    try { await pedirCodigo(); view = "codigo"; resendAt = Date.now() + ESPERA_REENVIO_MS; }
    catch (err) { formError = (err as Error).message; }
    busy = false; render();
  }, "submit");
}

/** O service worker pede o código (e abre a verificação anti-robô, se ligada). */
async function pedirCodigo() {
  const r = (await send({ to: "background", type: "email-start", email })) as { ok: boolean; error?: string } | undefined;
  if (!r?.ok) throw new Error(r?.error ?? "Não foi possível enviar o código. Tente de novo.");
}

async function doLogin(fn: () => Promise<Auth>) {
  formError = ""; busy = true;
  try {
    auth = await fn(); await api.saveAuth(auth); await chrome.storage.local.remove("loginPendente"); formError = ""; view = "auto"; loadUsage(); loadRecentes();
    // A gravação que parou por sessão expirada vai sozinha agora, como a tela de entrar promete (#403).
    if (reenviarAoEntrar(rec, api.MSG_SESSAO_EXPIRADA)) void send({ to: "background", type: "retry-upload" });
  }
  catch (err) { formError = (err as Error).message; }
  busy = false; render();
}

// Uma verificação do código por vez (#399): fica fora da tela, que é redesenhada a cada render().
const verificacao = new UmaPorVez((codigo: string) => doLogin(() => api.verifyEmailCode(email, codigo)));

function telaCodigo() {
  app.innerHTML = shell(`
    <h1 class="c" style="margin-top:8px">Digite o código</h1>
    <p class="c sec">Enviamos um código de 6 dígitos para<br><b style="color:var(--texto)">${esc(email)}</b></p>
    <div class="codigo" id="caixas">${[0, 1, 2, 3, 4, 5].map((i) => `<input inputmode="numeric" maxlength="1" autocomplete="${i ? "off" : "one-time-code"}" aria-label="Dígito ${i + 1}">`).join("")}</div>
    ${formError ? `<p class="erro-msg c" role="alert">${esc(formError)}</p>` : ""}
    <button class="btn pri" id="verificar" disabled>Entrar</button>
    <p class="c sec" id="reenviar"></p>
    <button class="btn gho md" id="trocar">Trocar e-mail</button>`, "", false);
  const boxes = [...document.querySelectorAll<HTMLInputElement>("#caixas input")];
  const code = () => boxes.map((b) => b.value).join("");
  const sync = () => { ($("#verificar") as HTMLButtonElement).disabled = code().length !== 6 || verificacao.ocupado; };
  const fill = (digits: string, inicio = 0) => {
    const { valores, foco } = distribuirDigitos(boxes.map((b) => b.value), inicio, digits);
    valores.forEach((v, i) => (boxes[i]!.value = v));
    boxes[foco]!.focus();
    sync();
    if (code().length === DIGITOS_CODIGO) submit();
  };
  const submit = () => {
    const vai = verificacao.rodar(code());
    ($("#verificar") as HTMLButtonElement).disabled = true; // volta com a tela redesenhada no fim do doLogin
    return vai.then(() => {
      if (formError) { boxes.forEach((b) => (b.value = "")); boxes[0]?.focus(); }
    });
  };
  boxes.forEach((b, i) => {
    b.addEventListener("input", () => {
      const digitos = b.value.replace(/\D/g, "");
      if (digitos.length > 1) return fill(digitos, i); // código inteiro numa caixa só (#382)
      b.value = digitos;
      if (b.value && i < 5) boxes[i + 1]!.focus();
      sync();
      if (code().length === 6) submit();
    });
    b.addEventListener("keydown", (e) => { if (e.key === "Backspace" && !b.value && i > 0) boxes[i - 1]!.focus(); });
    b.addEventListener("paste", (e) => { e.preventDefault(); fill((e.clipboardData?.getData("text") ?? "").replace(/\D/g, "")); });
  });
  boxes[0]!.focus();
  on("#verificar", () => submit());
  on("#trocar", () => { view = "auto"; formError = ""; void chrome.storage.local.remove("loginPendente"); render(); });
  atualizarReenvio();
}

// Troca só o texto ou o botão de reenviar, sem redesenhar a tela: as caixas do código e o foco ficam (#381).
function atualizarReenvio() {
  const el = $("#reenviar"); if (!el) return;
  const s = segundosParaReenviar(resendAt);
  el.innerHTML = htmlDoReenvio(s, esc);
  $("#reenvia")?.addEventListener("click", async () => {
    try { await pedirCodigo(); resendAt = Date.now() + ESPERA_REENVIO_MS; formError = ""; } catch (err) { formError = (err as Error).message; }
    render();
  });
}

// #428: o popup aberto depois do captcha acompanha o pedido do código, que roda no service worker.
function acompanharPedido(lp: LoginPendente | undefined) {
  if (view === "codigo") return; // a tela do código cuida do próprio reenvio
  const fase = faseDoLogin(lp);
  if (fase === "codigo") {
    email = lp!.email; view = "codigo"; resendAt = lp!.sentAt + ESPERA_REENVIO_MS; busy = false; formError = "";
    render();
  } else if (fase === "falhou") {
    busy = false; formError = lp!.erro!;
    void chrome.storage.local.remove("loginPendente");
    render();
  }
}

function telaRecentes(): TelaRecentes {
  if (!auth || rec) return "outra";
  if (view === "consent") return "consent";
  if (view === "auto") return "pronto";
  return "outra";
}

async function telaPronto() {
  const tab = await activeTab();
  if (!podeEscreverPronto(telaRecentes(), !!auth)) return;
  const pf = detectPlatform(tab?.url ?? "");
  const isMeeting = pf.ok && PLATAFORMAS_DE_REUNIAO.includes(pf.name);
  const teclaGravar = teclaDoComando(await chrome.commands.getAll(), "gravar");
  if (!podeEscreverPronto(telaRecentes(), !!auth)) return;
  app.innerHTML = shell(`
    <div class="card tab"><div class="glifo">${VIDEO}</div><div>
      <b>${isMeeting ? `Reunião no ${esc(pf.name)}` : pf.ok ? esc(tab?.title?.slice(0, 40) || pf.name) : "Nenhuma aba gravável"}</b><br>
      <span style="color:${isMeeting ? "var(--ok)" : "var(--aviso)"};font-size:13px;font-weight:500">${isMeeting ? '<span class="ponto"></span>aba atual' : pf.ok ? "Não parece uma reunião, mas dá pra gravar" : "Abra a aba da reunião e clique de novo"}</span></div></div>
    <label class="f">Título da reunião<input id="titulo" type="text" maxlength="${TITULO_MAX}" value="${esc(titulo ?? sugestaoDeTitulo(tab))}" autocomplete="off" spellcheck="true"></label>
    <label class="f">Tipo de reunião<select id="tipo">${MEETING_TYPES.map((t) => `<option value="${t.value}" ${t.value === meetingType ? "selected" : ""}>${t.label}</option>`).join("")}</select></label>
    <label class="chk"><input type="checkbox" id="mic" ${mic ? "checked" : ""}> Incluir meu microfone</label>
    ${mic ? `<label class="f">Microfone<select id="microfone">${microfones.map((o) => `<option value="${esc(o.id)}" ${o.id === micId ? "selected" : ""}>${esc(o.nome)}</option>`).join("")}</select></label>` : ""}
    ${micAviso ? `<p class="msg aviso" role="status">${esc(micAviso)}</p>` : ""}
    ${avisoDescarte && avisoDescarte.tipo !== "falha" ? `<p class="msg${avisoDescarte.tipo === "aviso" ? " aviso" : ""}" role="status">${esc(avisoDescarte.texto)}${avisoDescarte.tipo === "aviso" && avisoDescarte.meetingId ? ` <a href="${esc(`${config.appUrl}/app/reuniao/?id=${encodeURIComponent(avisoDescarte.meetingId)}`)}" target="_blank" rel="noopener">Abrir a reunião</a>` : ""}</p>` : ""}
    ${apiForaMsg ? `<p class="msg aviso" role="status">${esc(apiForaMsg)} Dá para gravar: o áudio fica guardado e vai quando a conexão voltar.</p>` : ""}
    ${formError ? `<p class="erro-msg" role="alert">${esc(formError)}</p>` : ""}
    <button class="btn pri" id="comecar" ${pf.ok ? "" : "disabled"}>Começar a gravar</button>
    ${htmlDoUso(usage)}
    <p class="nota">${LOCK}<span>${mic ? "A aba e o seu microfone são gravados." : "Só a aba é gravada. Seu microfone fica de fora."}</span></p>
    ${teclaGravar ? `<p class="nota atalho">Atalho: <kbd>${esc(teclaGravar)}</kbd> começa e para a gravação.</p>` : ""}
    <div id="ultimas-reunioes">${htmlBlocoRecentes(recentes)}</div>
    ${feedbackEnviado ? `<p class="msg" role="status">${esc(MSG_FEEDBACK_OBRIGADO)}</p>` : `<button class="btn gho md" id="abrir-feedback">Enviar feedback</button>`}`);
  feedbackEnviado = false; // o agradecimento aparece uma vez
  on("#abrir-feedback", () => { view = "feedback"; feedbackErro = ""; render(); });
  on("#titulo", (e) => (titulo = (e.target as HTMLInputElement).value), "input");
  // Trocar o tipo refaz a tela: se o título ainda é o padrão, ele acompanha o tipo novo.
  on("#tipo", (e) => { meetingType = (e.target as HTMLSelectElement).value as MeetingType; render(); }, "change");
  on("#mic", async (e) => {
    const el = e.target as HTMLInputElement;
    mic = el.checked;
    if (mic) {
      try { (await navigator.mediaDevices.getUserMedia({ audio: true })).getTracks().forEach((t) => t.stop()); }
      catch { mic = false; formError = "Permissão do microfone negada. Libere em chrome://settings/content/microphone."; }
      if (mic) await carregarMicrofones(); // com a permissão, a lista vem com os nomes
    }
    render();
  }, "change");
  on("#microfone", async (e) => {
    micId = (e.target as HTMLSelectElement).value;
    micAviso = "";
    await chrome.storage.local.set({ [CHAVE_MICROFONE]: micId });
  }, "change");
  on("#comecar", () => { view = "consent"; formError = ""; avisoDescarte = null; render(); });
}

// ---------------------------------------------------------------- enviar feedback (#473)
let feedbackTexto = "";
let feedbackErro = "";
let feedbackEnviado = false;
let enviandoFeedback = false;
function telaFeedback() {
  app.innerHTML = shell(`
    <h1 style="margin-top:8px">Enviar feedback</h1>
    <p class="sec">Conte o que deu errado ou o que poderia ser melhor. A versão da extensão e a plataforma da reunião vão junto.</p>
    <label class="f">Seu feedback<textarea id="feedback-texto" rows="6" maxlength="${FEEDBACK_MAX}">${esc(feedbackTexto)}</textarea></label>
    ${feedbackErro ? `<p class="erro-msg" role="alert">${esc(feedbackErro)}</p>` : ""}
    <button class="btn pri" id="feedback-enviar" ${enviandoFeedback ? "disabled" : ""}>${enviandoFeedback ? "Enviando…" : "Enviar"}</button>
    <button class="btn gho md" id="feedback-cancelar">Cancelar</button>`);
  const campo = $("#feedback-texto") as HTMLTextAreaElement | null;
  campo?.focus();
  on("#feedback-texto", (e) => (feedbackTexto = (e.target as HTMLTextAreaElement).value), "input");
  on("#feedback-cancelar", () => { view = "auto"; feedbackErro = ""; render(); });
  on("#feedback-enviar", () => void enviarFeedback());
}
async function enviarFeedback() {
  feedbackErro = erroDoFeedback(feedbackTexto);
  if (feedbackErro || enviandoFeedback) return render();
  enviandoFeedback = true; render();
  try {
    await api.enviarFeedback(feedbackTexto, contextoFeedback(chrome.runtime.getManifest().version, (await activeTab())?.url));
    feedbackTexto = ""; feedbackEnviado = true; view = "auto";
  } catch (e) { feedbackErro = (e as Error).message; }
  enviandoFeedback = false; render();
}

/** Lista os microfones e confere a escolha guardada (#251). Se ela sumiu, volta pro padrão e avisa. */
async function carregarMicrofones() {
  const st = await chrome.storage.local.get([CHAVE_MICROFONE, "microfoneSumiu"]);
  let dispositivos: MediaDeviceInfo[] = [];
  try { dispositivos = await navigator.mediaDevices.enumerateDevices(); } catch { /* sem lista: fica só o padrão */ }
  microfones = opcoesMicrofone(dispositivos);
  const escolha = conferirEscolha(st[CHAVE_MICROFONE], microfones, listaConfiavel(dispositivos));
  micId = escolha.id;
  if (escolha.sumiu) await chrome.storage.local.set({ [CHAVE_MICROFONE]: "" });
  // A gravação também avisa quando teve de cair no padrão (o offscreen não acha o aparelho).
  if (escolha.sumiu || st.microfoneSumiu) micAviso = MSG_MICROFONE_SUMIU;
  if (st.microfoneSumiu) await chrome.storage.local.remove("microfoneSumiu");
}

async function loadRecentes() {
  const marcaAntes = await api.getToken();
  let itens: ItemRecente[] = [];
  let sessaoExpiradaResposta = false;
  try { itens = montarRecentes(await api.ultimasReunioes(), config.appUrl); }
  catch (e) { sessaoExpiradaResposta = (e as Error).message === api.MSG_SESSAO_EXPIRADA; }
  const efeito = aplicarChegadaDaLista(
    { tela: telaRecentes(), avisei: false, bloco: "" },
    { marcaAntes, marcaAgora: await api.getToken(), sessaoExpirada: sessaoExpiradaResposta, html: htmlBlocoRecentes(itens) },
  );
  if (!efeito.atualizarBloco || !podeEscreverPronto(telaRecentes(), !!auth)) return;
  recentes = itens;
  const bloco = document.getElementById("ultimas-reunioes");
  if (bloco) bloco.innerHTML = efeito.estado.bloco;
}

function telaConsent() {
  app.innerHTML = shell(`
    <div class="selo"><span class="glifo" style="background:var(--aviso-bg);border-color:var(--aviso-bg);border-radius:50%"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#B45309" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3 2 20h20z"/><path d="M12 10v5M12 18h.01"/></svg></span><h2>Avise os participantes</h2></div>
    <p class="sec">Quem está na chamada precisa saber que o áudio vai ser gravado. Cole esta mensagem no chat da reunião:</p>
    <div class="msg" id="msg">${esc(MSG_CONSENT)}</div>
    <button class="btn sec md" id="copiar">Copiar mensagem</button>
    <label class="chk"><input type="checkbox" id="avisei"> Já avisei</label>
    ${formError ? `<p class="erro-msg" role="alert">${esc(formError)}</p>` : ""}
    <div class="row"><button class="btn gho" id="cancelar" style="flex:.5">Cancelar</button><button class="btn pri" id="gravar" disabled>Gravar</button></div>
    <p class="c mudo">O botão Gravar libera depois que você marcar "Já avisei".</p>`);
  on("#copiar", async () => {
    try { await navigator.clipboard.writeText(MSG_CONSENT); ($("#copiar") as HTMLElement).textContent = "Copiado!"; }
    catch { formError = "Não deu pra copiar. Selecione o texto e copie à mão."; render(); }
  });
  on("#avisei", (e) => (($("#gravar") as HTMLButtonElement).disabled = !(e.target as HTMLInputElement).checked), "change");
  on("#cancelar", () => { view = "auto"; render(); });
  on("#gravar", iniciar);
}

async function iniciar() {
  const btn = $("#gravar") as HTMLButtonElement; btn.disabled = true;
  try {
    const tab = await activeTab();
    if (!tab?.id) throw new Error("Nenhuma aba ativa.");
    const pf = detectPlatform(tab.url ?? "");
    const streamId = await new Promise<string>((ok, no) => chrome.tabCapture.getMediaStreamId({ targetTabId: tab.id }, (id) => (chrome.runtime.lastError || !id ? no(new Error(chrome.runtime.lastError?.message ?? "Sem acesso ao áudio da aba.")) : ok(id))));
    const title = normalizarTitulo(titulo ?? sugestaoDeTitulo(tab), tituloReuniao(meetingType));
    const r = await send({ to: "background", type: "start", streamId, tabId: tab.id, platform: pf.name, title, meetingType, mic }) as { ok: boolean; error?: string };
    if (!r.ok) throw new Error(r.error);
    // Marcou "Já avisei" nesta reunião: o atalho de teclado pode gravar de novo aqui sem perguntar (#194).
    const avisado: Avisado = { tabId: tab.id, reuniao: chaveReuniao(tab.url ?? ""), meetingType, mic };
    await chrome.storage.local.set({ avisado });
    view = "auto";
    titulo = null;
  } catch (e) { captureError = (e as Error).message; view = "erro-captura"; }
  render();
}

function telaGravando(r: RecState) {
  const pausado = r.status === "paused";
  app.innerHTML = shell(`
    <div class="${pausado ? "pausado" : ""}" style="display:flex;flex-direction:column;gap:12px;margin-top:8px">
    <div class="rec"><span class="d"></span><span>${pausado ? "Pausada" : "Gravando"}</span><span class="sec" id="tempo">· ${fmtTime(elapsedMs(r))}</span></div>
    <p class="c sec" style="font-size:13px;font-weight:500">${esc(r.platform)} · ${esc(MEETING_TYPES.find((t) => t.value === r.type)?.label ?? "")}</p>
    ${r.semSom && !pausado ? `<p class="msg aviso" role="status">${esc(MSG_SEM_SOM)}</p>` : ""}
    ${r.live && r.meetingId ? `<p class="c"><span class="selo-vivo"><span class="d"></span>Ao vivo</span></p>` : ""}
    <div class="card"><div class="onda">${Array.from({ length: 34 }, (_, i) => `<i style="animation-delay:${(i * 0.07).toFixed(2)}s;height:${20 + Math.abs(Math.sin(i * 0.55)) * 60}%"></i>`).join("")}</div></div>
    <div class="row"><button class="btn sec" id="pausar" style="flex:.8">${pausado ? "Retomar" : "Pausar"}</button><button class="btn pri" id="parar">Parar</button></div>
    ${avisoDescarte?.tipo === "falha" && !confirmandoDescarte ? `<p class="msg aviso" role="alert">${esc(avisoDescarte.texto)}</p>` : ""}
    ${confirmandoDescarte ? `<div class="sair descarte" role="alertdialog" aria-labelledby="descartar-pergunta">
      <p id="descartar-pergunta">${esc(PERGUNTA_DESCARTAR)}</p>
      <div class="row"><button class="btn sec md" id="descartar-cancelar">Cancelar</button><button class="btn perigo md" id="descartar-apagar">Apagar</button></div>
    </div>` : `<button class="btn gho md" id="descartar-gravacao" aria-haspopup="dialog">Descartar gravação</button>`}
    ${r.live && r.meetingId ? `<a class="btn gho md" id="ver-ao-vivo" href="${esc(`${config.appUrl}/app/reuniao/?id=${encodeURIComponent(r.meetingId)}`)}" target="_blank" rel="noopener">Ver a transcrição ao vivo</a>` : ""}
    ${r.liveError ? `<p class="c mudo">${esc(r.liveError)} A gravação continua e vai inteira quando você parar.</p>` : ""}
    <p class="nota">${LOCK}<span>O áudio fica guardado na sua conta por 7 dias no Grátis e 1 ano nos planos pagos, e você pode apagar quando quiser.</span></p>
    <p class="c mudo">Pode trocar de aba: a gravação continua.</p>
    ${teclaPausar ? `<p class="c mudo atalho"><kbd>${esc(teclaPausar)}</kbd> ${pausado ? "retoma" : "pausa"} a gravação.</p>` : ""}</div>`);
  on("#pausar", () => send({ to: "background", type: pausado ? "resume" : "pause" }));
  on("#parar", () => send({ to: "background", type: "stop" }));
  window.clearInterval(tickTimer);
  if (!pausado) tickTimer = window.setInterval(() => { const t = $("#tempo"); if (t && rec) t.textContent = `· ${fmtTime(elapsedMs(rec))}`; }, 500);
}

/** "em 45 s", "em 3 min": quanto falta para o envio adiado tentar de novo (#185). */
function falta(ate: number) {
  const s = Math.max(0, Math.ceil((ate - Date.now()) / 1000));
  return s < 60 ? `em ${s} s` : `em ${Math.ceil(s / 60)} min`;
}

function telaAdiado(r: RecState) {
  app.innerHTML = shell(`
    <h1 style="margin-top:8px">Envio adiado</h1>
    <p class="sec" style="font-size:13px;font-weight:500">${esc(r.title)} · ${fmtTime(r.accumulatedMs)}</p>
    <div class="card"><div class="sec" style="font-weight:600;font-size:13px;margin-bottom:8px" id="adiado">Envio adiado: tento de novo ${falta(r.adiadoAte!)}</div>
      <p class="mudo">A Ouvira recebeu muitos envios seus em pouco tempo. A gravação está guardada aqui e vai sozinha.</p></div>
    <p class="nota"><span>Deixe o Chrome aberto até terminar. Você pode fechar este popup.</span></p>`);
  tickTimer = window.setInterval(() => {
    if (!rec?.adiadoAte || rec.adiadoAte <= Date.now()) return render(); // hora de tentar: volta para a barra de envio
    const t = $("#adiado");
    if (t) t.textContent = `Envio adiado: tento de novo ${falta(rec.adiadoAte)}`;
  }, 1000);
}

function telaEnviando(r: RecState) {
  if (r.adiadoAte && r.adiadoAte > Date.now()) return telaAdiado(r);
  const mb = (b: number) => (b / 1048576).toFixed(0);
  const pct = porcentagem(r.progress);
  app.innerHTML = shell(`
    <h1 style="margin-top:8px">Salvando na sua conta</h1>
    <p class="sec" style="font-size:13px;font-weight:500">${esc(r.title)} · ${fmtTime(r.accumulatedMs)}</p>
    <div class="card"><div class="sec" style="font-weight:600;font-size:13px;margin-bottom:8px">${r.live ? "Enviando o fim da gravação…" : `Salvando na sua conta…${r.totalBytes ? ` · ${mb(r.uploadedBytes)} de ${mb(r.totalBytes)} MB` : ""}`} · ${pct}%</div>
      ${barraEnvio(pct)}
      <p class="mudo" style="margin-top:8px">Mantenha a internet ligada até terminar.</p></div>
    <div class="etapas"><b>Próximas etapas</b><span>1. Salvando · 2. Transcrevendo · 3. Resumo pronto</span></div>
    <p class="nota"><span>Quando terminar de salvar, a Ouvira começa a transcrever sozinha. Você pode fechar este popup.</span></p>`);
}

// Reunião enviada (#252): o popup consulta o status a cada 10 s enquanto está aberto.
const acompanhamento = new Acompanhamento((id) => api.statusDaReuniao(id), (e) => { estadoEnviada = e; atualizarEnviada(); });
let estadoEnviada: EstadoReuniao = { fase: "processando", texto: "Processando…", final: false };
let idAcompanhado = "";
let idEnviada = "";

function htmlEnviada(id: string) {
  const e = estadoEnviada;
  const explica = e.fase === "pronta" ? "A transcrição e o resumo estão prontos."
    : e.fase === "falhou" ? "Não conseguimos processar esta reunião. Veja os detalhes na Ouvira."
    : "A Ouvira está transcrevendo. Fica pronta em alguns minutos.";
  return `<p class="c"><span class="status-reuniao ${e.fase}" role="status">${esc(e.texto)}</span></p>
    <p class="c sec">${explica}</p>
    ${e.fase === "pronta" && id ? `<button class="btn pri" id="abrir">Abrir na Ouvira</button>` : ""}`;
}

function atualizarEnviada() {
  const bloco = document.getElementById("reuniao-enviada");
  if (!bloco) return;
  bloco.innerHTML = htmlEnviada(idEnviada);
  on("#abrir", () => void chrome.tabs.create({ url: linkDaReuniao(config.appUrl, idEnviada) }));
}

async function telaEnviado(r: RecState) {
  const guardado = (await chrome.storage.local.get(CHAVE_ULTIMA_REUNIAO))[CHAVE_ULTIMA_REUNIAO] as string | undefined;
  idEnviada = r.meetingId ?? guardado ?? "";
  if (idEnviada !== idAcompanhado) {
    idAcompanhado = idEnviada;
    estadoEnviada = { fase: "processando", texto: "Processando…", final: false };
    if (idEnviada) acompanhamento.iniciar(idEnviada);
  }
  app.innerHTML = shell(`
    <svg class="marca" style="height:130px" viewBox="0 0 512 512" aria-hidden="true"><path d="M225.28 1.85A256 256 0 0 0 225.28 510.15Z" fill="var(--texto)"/><path d="M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z" fill="var(--pri)"/></svg>
    <h1 class="c" style="font-size:22px">Reunião enviada</h1>
    <div id="reuniao-enviada"></div>
    <button class="btn gho md" id="outra">Gravar outra reunião</button>`, "O áudio fica guardado na sua conta por 7 dias no Grátis e 1 ano nos planos pagos; você pode apagar quando quiser");
  atualizarEnviada();
  on("#outra", async () => { await send({ to: "background", type: "dismiss" }); });
}

function telaErro(msg: string, onRetry: () => void) {
  app.innerHTML = shell(`
    <svg class="marca" style="height:90px" viewBox="0 0 512 512" aria-hidden="true"><path d="M225.28 1.85A256 256 0 0 0 225.28 510.15Z" fill="var(--texto)"/><path d="M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z" fill="var(--pri)"/></svg>
    <h1 class="c" style="font-size:19px">Não conseguimos capturar<br>o áudio desta aba</h1>
    ${msg ? `<p class="c erro-msg">${esc(msg)}</p>` : ""}
    <div class="card"><ol>
      <li><span class="num">1</span>Confirme que está na aba da reunião (Meet, Teams ou Zoom).</li>
      <li><span class="num">2</span>Clique no ícone da Ouvira de novo e permita o acesso ao áudio da aba, se o Chrome pedir.</li>
      <li><span class="num">3</span>Se não resolver, recarregue a aba da reunião e tente de novo.</li></ol></div>
    <button class="btn pri" id="retry">Tentar de novo</button>`);
  on("#retry", onRetry);
}

/** O envio falhou depois de gravar (API fora, sessão expirada): o áudio continua no offscreen (#169). */
function telaErroEnvio(r: RecState) {
  const dona = outraConta(r, auth); // #432: com outra conta logada, não oferece reenviar
  app.innerHTML = shell(`
    <svg class="marca" style="height:90px" viewBox="0 0 512 512" aria-hidden="true"><path d="M225.28 1.85A256 256 0 0 0 225.28 510.15Z" fill="var(--texto)"/><path d="M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z" fill="var(--pri)"/></svg>
    <h1 class="c" style="font-size:19px">A gravação ainda não foi salva</h1>
    ${r.error && !dona ? `<p class="c erro-msg" role="alert">${esc(r.error)}</p>` : ""}
    <p class="c sec">${esc(r.title)} · ${fmtTime(r.accumulatedMs)}. ${MSG_GUARDADA}</p>
    ${dona ? `<p class="c erro-msg" role="alert">${esc(msgOutraConta(dona))}</p>` : `<button class="btn pri" id="reenviar-gravacao">Tentar de novo</button>`}
    ${r.downloadUrl ? `<a class="btn gho md" id="baixar" href="${esc(r.downloadUrl)}" download="${esc(nomeArquivo(r.title))}">Baixar o arquivo</a>`
      : `<button class="btn gho md" id="baixar-guardada" hidden>Baixar o arquivo</button>`}
    <button class="btn gho md" id="descartar">Descartar gravação</button>`);
  // #434: sem o endereço do offscreen (o Chrome reabriu), baixa o que ficou guardado no IndexedDB.
  if (!r.downloadUrl) void temGuardada().then((tem) => {
    const b = $("#baixar-guardada") as HTMLButtonElement | null;
    if (b && comoBaixar(r, tem) === "guardada") b.hidden = false;
  });
  on("#baixar-guardada", () => void baixarGuardada(r.title));
  on("#reenviar-gravacao", () => send({ to: "background", type: "retry-upload" }));
  on("#descartar", () => { if (confirmarDescarte()) void send({ to: "background", type: "dismiss" }); });
}
/** #434: lê o áudio guardado e baixa com o mesmo nome do link de sempre. */
async function baixarGuardada(titulo: string) {
  const g = await lerGuardada().catch(() => undefined);
  if (!g) return;
  const url = URL.createObjectURL(g.blob);
  const a = Object.assign(document.createElement("a"), { href: url, download: nomeArquivo(titulo) });
  document.body.append(a); a.click(); a.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
}
/** Nome do arquivo baixado: título sem caracteres que o sistema não aceita. */
const nomeArquivo = (titulo: string) => `ouvira-${(titulo || "reuniao").replace(/[\\/:*?"<>|]+/g, "-").slice(0, 60)}.webm`;

const confirmarDescarte = () => {
  const b = $("#descartar") as HTMLButtonElement | null;
  if (b && b.dataset.confirmar) return true;
  if (b) { b.dataset.confirmar = "1"; b.textContent = "Toque de novo para apagar o áudio"; }
  return false;
};

// ---------------------------------------------------------------- sair da conta (#268)
async function sair() {
  confirmandoSaida = false;
  await api.logout(); auth = null; usage = null; recentes = []; render();
}
const fecharConfirmacao = () => { confirmandoSaida = false; render(); $("#avatar")?.focus(); };

// ---------------------------------------------------------------- descartar a gravação (#357)
const fecharDescarte = () => { confirmandoDescarte = false; render(); $("#descartar-gravacao")?.focus(); };
async function descartar() {
  const meetingId = rec?.live ? rec.meetingId : undefined;
  confirmandoDescarte = false;
  const r = (await send({ to: "background", type: "discard" })) as ResultadoDescarte | undefined;
  avisoDescarte = { ...avisoDoDescarte(r), meetingId };
  if (r?.ok) rec = undefined; // o background já apagou; não espera o storage avisar
  render();
}
/** Ao abrir a confirmação, o foco vai para "Cancelar"; num render no meio, fica onde a pessoa deixou. */
function focarConfirmacao() {
  if (confirmandoSaida) $(`#${botaoComFoco(focoSair)}`)?.focus();
  else if (confirmandoDescarte) $(`#${focoDoDescarte(focoDescarte)}`)?.focus();
}
app.addEventListener("focusin", (e) => {
  const id = (e.target as HTMLElement).id;
  if (id === "sair-cancelar" || id === "sair-confirmar") focoSair = id;
  if (id === "descartar-cancelar" || id === "descartar-apagar") focoDescarte = id;
});
// Um ouvinte só para todas as telas: as telas são recriadas a cada render.
app.addEventListener("click", (e) => {
  const id = (e.target as HTMLElement).closest("button")?.id;
  if (id === "avatar") { confirmandoSaida = !confirmandoSaida; focoSair = null; render(); }
  else if (id === "sair-cancelar") fecharConfirmacao();
  else if (id === "sair-confirmar") void sair();
  else if (id === "descartar-gravacao") { confirmandoDescarte = true; focoDescarte = null; render(); }
  else if (id === "descartar-cancelar") fecharDescarte();
  else if (id === "descartar-apagar") void descartar();
});
document.addEventListener("keydown", (e) => {
  if (e.key !== "Escape") return;
  if (confirmandoSaida) { e.preventDefault(); fecharConfirmacao(); }
  else if (confirmandoDescarte) { e.preventDefault(); fecharDescarte(); }
});

// ---------------------------------------------------------------- roteamento
let apiForaMsg = "";
async function loadUsage() {
  try { usage = await api.getUsage(); apiForaMsg = ""; render(); }
  catch (e) { apiForaMsg = (e as Error).message === api.MSG_API_FORA ? api.MSG_API_FORA : ""; render(); }
}

/** Id do elemento com foco dentro do popup, para devolver o foco depois do render (#366). */
const idComFoco = () => {
  const el = document.activeElement;
  return el instanceof HTMLElement && el.id && app.contains(el) ? el.id : null;
};
const focoPerdido = () => !document.activeElement || document.activeElement === document.body;

function render() {
  const antes = idComFoco();
  const devolver = () => {
    const id = focoParaRestaurar(antes, (i) => !!document.getElementById(i), focoPerdido());
    if (id) document.getElementById(id)?.focus();
  };
  const r = desenhar();
  if (r instanceof Promise) void r.then(devolver); else devolver();
}

function desenhar(): void | Promise<void> {
  window.clearInterval(tickTimer);
  if (rec?.status !== "done") { acompanhamento.parar(); idAcompanhado = ""; } // saiu da tela da reunião enviada
  if (!auth || saidaBloqueada(rec)) confirmandoSaida = false;
  if (!podeDescartar(rec)) confirmandoDescarte = false; // parou ou terminou enquanto a confirmação estava aberta
  if (!avisoContinua(avisoDescarte, rec)) avisoDescarte = null;
  window.setTimeout(focarConfirmacao);
  // Gravação em andamento aparece mesmo se a sessão expirar no meio: ela continua no offscreen.
  if (rec && (rec.status === "recording" || rec.status === "paused")) return telaGravando(rec);
  if (rec?.status === "uploading") return telaEnviando(rec);
  if (!auth) return view === "codigo" ? telaCodigo() : telaEntrar();
  if (rec) {
    if (rec.status === "done") return void telaEnviado(rec);
    if (rec.status === "error" && rec.retryable) return telaErroEnvio(rec);
    if (rec.status === "error") return telaErro(rec.error ?? "", () => send({ to: "background", type: "dismiss" }));
  }
  if (view === "erro-captura") return telaErro(captureError, () => { view = "consent"; render(); });
  if (view === "consent") return telaConsent();
  if (view === "feedback") return telaFeedback();
  return telaPronto().then(focarConfirmacao);
}

(async function main() {
  await api.renovarSessao(); // perto de vencer, troca o token antes de mostrar a tela (#230)
  teclaPausar = teclaDoComando(await chrome.commands.getAll(), "pausar");
  auth = await api.getAuth();
  rec = (await chrome.storage.local.get("rec")).rec;
  sessaoExpirada = !!(await chrome.storage.local.get("sessaoExpirada")).sessaoExpirada;
  // Volta para a tela do código se o popup fechou enquanto o código era pedido.
  const lp = (await chrome.storage.local.get("loginPendente")).loginPendente as LoginPendente | undefined;
  if (!auth && lp) {
    email = lp.email;
    const fase = faseDoLogin(lp);
    if (fase === "codigo") { view = "codigo"; resendAt = lp.sentAt + ESPERA_REENVIO_MS; }
    if (fase === "pedindo") busy = true; // #428: o código ainda está sendo pedido; não pede de novo
    if (fase === "falhou") { formError = lp.erro!; await chrome.storage.local.remove("loginPendente"); }
  }
  // O atalho de teclado pediu o consentimento (#194): abre direto em "Avise os participantes".
  const { abrirConsent } = await chrome.storage.local.get("abrirConsent");
  if (abrirConsent) {
    await chrome.storage.local.remove("abrirConsent");
    if (auth && (abrirConsent as number) > Date.now()) view = "consent";
  }
  if (auth) { loadUsage(); loadRecentes(); }
  await carregarMicrofones();
  render();
  chrome.storage.onChanged.addListener((c, area) => {
    if (area !== "local") return;
    if (c.rec) { rec = c.rec.newValue; render(); }
    if (c.loginPendente && !auth) acompanharPedido(c.loginPendente.newValue as LoginPendente | undefined);
    if (c.sessaoExpirada) sessaoExpirada = !!c.sessaoExpirada.newValue;
    if (c.auth || c.sessaoExpirada) { auth = (c.auth ? c.auth.newValue : auth) ?? null; if (!auth) recentes = []; render(); }
  });
  window.setInterval(() => { if (view === "codigo" && $("#reenviar")) { const s = segundosParaReenviar(resendAt); const acao = acaoDoTique(s, !!$("#reenvia")); if (acao !== "nada") atualizarReenvio(); } }, 1000);
})();
