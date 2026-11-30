import "@fontsource-variable/inter";
import "./popup.css";
import * as api from "./api";
import { config, isDemo } from "./config";
import { elapsedMs, fmtTime, MEETING_TYPES, type Auth, type MeetingType, type Msg, type RecState, type Usage } from "./types";

const app = document.getElementById("app")!;
const MSG_CONSENT = "Oi! Vou gravar o áudio desta reunião com a Ouvira para gerar o resumo. Tudo bem?";
const GOOGLE_G = `<svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l3.66-2.84z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></svg>`;
const LOCK = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>`;
const VIDEO = `<svg width="20" height="20" viewBox="0 0 24 24" fill="#57534E" aria-hidden="true"><rect x="3" y="7" width="12" height="10" rx="2"/><path d="M16 11l5-3v8l-5-3z"/></svg>`;

type View = "auto" | "codigo" | "consent" | "erro-captura";
let view: View = "auto";
let auth: Auth | null = null;
let rec: RecState | undefined;
let usage: Usage | null = null;
let email = "";
let meetingType: MeetingType = "geral";
let mic = false;
let formError = "";
let busy = false;
let resendAt = 0;
let tickTimer: number | undefined;
let captureError = "";

const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]!);
const send = (m: Msg) => chrome.runtime.sendMessage(m) as Promise<any>;
const $ = <T extends HTMLElement>(sel: string) => document.querySelector(sel) as T | null;
const on = (sel: string, fn: (e: Event) => void, ev = "click") => $(sel)?.addEventListener(ev, fn);

function detectPlatform(url: string): { ok: boolean; name: string } {
  try {
    const u = new URL(url);
    if (u.hostname === "meet.google.com") return { ok: true, name: "Google Meet" };
    if (u.hostname === "teams.microsoft.com" || u.hostname === "teams.live.com") return { ok: true, name: "Microsoft Teams" };
    if (u.hostname.endsWith("zoom.us")) return { ok: true, name: "Zoom" };
    return { ok: /^https?:$/.test(u.protocol), name: u.hostname };
  } catch { return { ok: false, name: "" }; }
}
async function activeTab() {
  const [t] = await chrome.tabs.query({ active: true, currentWindow: true });
  return t;
}
const initials = (a: Auth) => (a.user.name ?? a.user.email).split(/[\s@.]+/).filter(Boolean).slice(0, 2).map((x) => x[0]!.toUpperCase()).join("");

const shell = (body: string, footer = "", logged = !!auth) => `
<header><img src="icons/icon-32.png" alt=""><b>Ouvira</b>${logged && auth ? `<button class="avatar" id="avatar" title="${esc(auth.user.email)} · clique para sair" aria-label="Sair da conta">${esc(initials(auth))}</button>` : ""}</header>
<main>${body}</main>${footer ? `<footer>${footer}</footer>` : ""}`;

// ---------------------------------------------------------------- telas
function telaEntrar() {
  app.innerHTML = shell(`
    <img class="mascote" src="img/guara-sentado.png" alt="">
    <h1 class="c">Conecte sua conta Ouvira</h1>
    <p class="c sec">Entre para gravar reuniões do Meet e do Teams e receber o resumo por e-mail.</p>
    <button class="btn goo" id="google">${GOOGLE_G}<span>Entrar com Google</span></button>
    <div class="ou">ou entre com seu e-mail</div>
    <form id="f-email" class="row" style="flex-direction:column">
      <label class="f">E-mail<input type="email" id="email" required autocomplete="email" placeholder="voce@empresa.com" value="${esc(email)}"></label>
      <button class="btn pri" id="enviar-codigo" ${busy ? "disabled" : ""}>Enviar código</button>
    </form>
    ${formError ? `<p class="erro-msg" role="alert">${esc(formError)}</p>` : ""}
    ${isDemo() ? `<p class="c mudo">Modo demo: o código de verificação é 123456.</p>` : `<p class="c mudo">Sem bot na chamada. A gente só ouve a aba.</p>`}`,
    "Ao entrar, você aceita os Termos e a Política de Privacidade", false);
  on("#google", async () => { await doLogin(() => api.loginWithGoogle()); });
  on("#f-email", async (e) => {
    e.preventDefault();
    email = ($("#email") as HTMLInputElement).value.trim();
    if (!email) return;
    busy = true; formError = ""; render();
    try { await api.startEmailLogin(email); view = "codigo"; resendAt = Date.now() + 60_000; }
    catch (err) { formError = (err as Error).message; }
    busy = false; render();
  }, "submit");
}

async function doLogin(fn: () => Promise<Auth>) {
  formError = ""; busy = true;
  try { auth = await fn(); await api.saveAuth(auth); view = "auto"; loadUsage(); }
  catch (err) { formError = (err as Error).message; }
  busy = false; render();
}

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
  const sync = () => { ($("#verificar") as HTMLButtonElement).disabled = code().length !== 6; };
  const fill = (digits: string) => {
    digits.split("").slice(0, 6).forEach((d, i) => (boxes[i]!.value = d));
    boxes[Math.min(digits.length, 5)]!.focus();
    sync();
    if (digits.length >= 6) submit();
  };
  const submit = () => doLogin(() => api.verifyEmailCode(email, code())).then(() => {
    if (formError) { boxes.forEach((b) => (b.value = "")); boxes[0]?.focus(); }
  });
  boxes.forEach((b, i) => {
    b.addEventListener("input", () => {
      b.value = b.value.replace(/\D/g, "").slice(-1);
      if (b.value && i < 5) boxes[i + 1]!.focus();
      sync();
      if (code().length === 6) submit();
    });
    b.addEventListener("keydown", (e) => { if (e.key === "Backspace" && !b.value && i > 0) boxes[i - 1]!.focus(); });
    b.addEventListener("paste", (e) => { e.preventDefault(); fill((e.clipboardData?.getData("text") ?? "").replace(/\D/g, "")); });
  });
  boxes[0]!.focus();
  on("#verificar", () => submit());
  on("#trocar", () => { view = "auto"; formError = ""; render(); });
  const upd = () => {
    const el = $("#reenviar"); if (!el) return;
    const s = Math.ceil((resendAt - Date.now()) / 1000);
    el.innerHTML = s > 0 ? `Reenviar em 0:${String(s).padStart(2, "0")}` : `<a href="#" class="link" id="reenvia">Reenviar código</a>`;
    $("#reenvia")?.addEventListener("click", async (e) => {
      e.preventDefault();
      try { await api.startEmailLogin(email); resendAt = Date.now() + 60_000; formError = ""; } catch (err) { formError = (err as Error).message; }
      render();
    });
  };
  upd();
}

async function telaPronto() {
  const tab = await activeTab();
  const pf = detectPlatform(tab?.url ?? "");
  const isMeeting = pf.ok && ["Google Meet", "Microsoft Teams", "Zoom"].includes(pf.name);
  const used = usage ? usage.minutesUsed : 0, lim = usage?.minutesLimit ?? 600;
  const hm = (m: number) => `${Math.floor(m / 60)}h ${String(m % 60).padStart(2, "0")}min`;
  app.innerHTML = shell(`
    <div class="card tab"><div class="glifo">${VIDEO}</div><div>
      <b>${isMeeting ? `Reunião no ${esc(pf.name)}` : pf.ok ? esc(tab?.title?.slice(0, 40) || pf.name) : "Nenhuma aba gravável"}</b><br>
      <span style="color:${isMeeting ? "var(--ok)" : "var(--aviso)"};font-size:13px;font-weight:500">${isMeeting ? '<span class="ponto"></span>aba atual' : pf.ok ? "Não parece uma reunião, mas dá pra gravar" : "Abra a aba da reunião e clique de novo"}</span></div></div>
    <label class="f">Tipo de reunião<select id="tipo">${MEETING_TYPES.map((t) => `<option value="${t.value}" ${t.value === meetingType ? "selected" : ""}>${t.label}</option>`).join("")}</select></label>
    <label class="chk"><input type="checkbox" id="mic" ${mic ? "checked" : ""}> Incluir meu microfone</label>
    ${formError ? `<p class="erro-msg" role="alert">${esc(formError)}</p>` : ""}
    <button class="btn pri" id="comecar" ${pf.ok ? "" : "disabled"}>Começar a gravar</button>
    <div style="border-top:1px solid var(--borda)"></div>
    <div><div class="sec" style="font-weight:600;font-size:13px;margin-bottom:6px">Uso do mês · ${hm(used)} de ${hm(lim)}</div>
      <div class="bar"><i style="width:${Math.min(100, (used / lim) * 100)}%"></i></div></div>
    <p class="nota">${LOCK}<span>${mic ? "A aba e o seu microfone são gravados." : "Só a aba é gravada. Seu microfone fica de fora."}</span></p>`);
  on("#avatar", async () => { await api.logout(); auth = null; usage = null; render(); });
  on("#tipo", (e) => (meetingType = (e.target as HTMLSelectElement).value as MeetingType), "change");
  on("#mic", async (e) => {
    const el = e.target as HTMLInputElement;
    mic = el.checked;
    if (mic) {
      try { (await navigator.mediaDevices.getUserMedia({ audio: true })).getTracks().forEach((t) => t.stop()); }
      catch { mic = false; formError = "Permissão do microfone negada. Libere em chrome://settings/content/microphone."; }
    }
    render();
  }, "change");
  on("#comecar", () => { view = "consent"; formError = ""; render(); });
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
    const title = `${MEETING_TYPES.find((t) => t.value === meetingType)!.label} · ${new Date().toLocaleDateString("pt-BR")}`;
    const r = await send({ to: "background", type: "start", streamId, tabId: tab.id, platform: pf.name, title, meetingType, mic }) as { ok: boolean; error?: string };
    if (!r.ok) throw new Error(r.error);
    view = "auto";
  } catch (e) { captureError = (e as Error).message; view = "erro-captura"; }
  render();
}

function telaGravando(r: RecState) {
  const pausado = r.status === "paused";
  app.innerHTML = shell(`
    <div class="${pausado ? "pausado" : ""}" style="display:flex;flex-direction:column;gap:12px;margin-top:8px">
    <div class="rec"><span class="d"></span><span>${pausado ? "Pausada" : "Gravando"}</span><span class="sec" id="tempo">· ${fmtTime(elapsedMs(r))}</span></div>
    <p class="c sec" style="font-size:13px;font-weight:500">${esc(r.platform)} · ${esc(MEETING_TYPES.find((t) => t.value === r.type)?.label ?? "")}</p>
    <div class="card"><div class="onda">${Array.from({ length: 34 }, (_, i) => `<i style="animation-delay:${(i * 0.07).toFixed(2)}s;height:${20 + Math.abs(Math.sin(i * 0.55)) * 60}%"></i>`).join("")}</div></div>
    <div class="row"><button class="btn sec" id="pausar" style="flex:.8">${pausado ? "Retomar" : "Pausar"}</button><button class="btn pri" id="parar">Parar e enviar</button></div>
    <p class="nota">${LOCK}<span>O áudio vai ser apagado depois do processamento.</span></p>
    <p class="c mudo">Pode trocar de aba: a gravação continua.</p></div>`);
  on("#pausar", () => send({ to: "background", type: pausado ? "resume" : "pause" }));
  on("#parar", () => send({ to: "background", type: "stop" }));
  window.clearInterval(tickTimer);
  if (!pausado) tickTimer = window.setInterval(() => { const t = $("#tempo"); if (t && rec) t.textContent = `· ${fmtTime(elapsedMs(rec))}`; }, 500);
}

function telaEnviando(r: RecState) {
  const mb = (b: number) => (b / 1048576).toFixed(0);
  const pct = Math.round(r.progress * 100);
  app.innerHTML = shell(`
    <h1 style="margin-top:8px">Enviando a reunião</h1>
    <p class="sec" style="font-size:13px;font-weight:500">${esc(r.title)} · ${fmtTime(r.accumulatedMs)}</p>
    <div class="card"><div class="sec" style="font-weight:600;font-size:13px;margin-bottom:8px">Enviando o áudio${r.totalBytes ? ` · ${mb(r.uploadedBytes)} de ${mb(r.totalBytes)} MB` : ""} · ${pct}%</div>
      <div class="bar" role="progressbar" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100"><i style="width:${pct}%"></i></div>
      <p class="mudo" style="margin-top:8px">Mantenha a internet ligada até terminar.</p></div>
    <div class="etapas"><b>Próximas etapas</b><span>1. Enviando · 2. Na fila · 3. Processando</span></div>
    <p class="nota"><span>Depois do envio você pode fechar este popup. Avisamos por e-mail quando o resumo ficar pronto.</span></p>`);
}

function telaEnviado(r: RecState) {
  app.innerHTML = shell(`
    <img class="mascote" src="img/guara-sentado.png" alt="" style="height:130px">
    <h1 class="c" style="font-size:22px">Reunião enviada!</h1>
    <p class="c sec">Avisamos por e-mail quando o resumo ficar pronto.</p>
    <a class="btn pri" id="abrir" href="${esc(`${config.appUrl}/reunioes/${r.meetingId ?? ""}`)}" target="_blank" rel="noopener">Abrir na Ouvira</a>
    <button class="btn gho md" id="outra">Gravar outra reunião</button>`, "O áudio original será apagado depois do processamento");
  on("#avatar", async () => { await api.logout(); auth = null; render(); });
  on("#outra", async () => { await send({ to: "background", type: "dismiss" }); });
}

function telaErro(msg: string, onRetry: () => void) {
  app.innerHTML = shell(`
    <img class="mascote" src="img/guara.png" alt="" style="height:90px">
    <h1 class="c" style="font-size:19px">Não conseguimos capturar<br>o áudio desta aba</h1>
    ${msg ? `<p class="c erro-msg">${esc(msg)}</p>` : ""}
    <div class="card"><ol>
      <li><span class="num">1</span>Confirme que está na aba da reunião (Meet, Teams ou Zoom).</li>
      <li><span class="num">2</span>Clique no ícone da Ouvira de novo e permita o acesso ao áudio da aba, se o Chrome pedir.</li>
      <li><span class="num">3</span>Se não resolver, recarregue a aba da reunião e tente de novo.</li></ol></div>
    <button class="btn pri" id="retry">Tentar de novo</button>`);
  on("#avatar", async () => { await api.logout(); auth = null; render(); });
  on("#retry", onRetry);
}

// ---------------------------------------------------------------- roteamento
async function loadUsage() { try { usage = await api.getUsage(); render(); } catch { /* segue sem uso */ } }

function render() {
  window.clearInterval(tickTimer);
  if (!auth) return view === "codigo" ? telaCodigo() : telaEntrar();
  if (rec) {
    if (rec.status === "recording" || rec.status === "paused") return telaGravando(rec);
    if (rec.status === "uploading") return telaEnviando(rec);
    if (rec.status === "done") return telaEnviado(rec);
    if (rec.status === "error") return telaErro(rec.error ?? "", () => send({ to: "background", type: "dismiss" }));
  }
  if (view === "erro-captura") return telaErro(captureError, () => { view = "consent"; render(); });
  if (view === "consent") return telaConsent();
  void telaPronto().then(() => $("#avatar") && on("#avatar", async () => { await api.logout(); auth = null; usage = null; render(); }));
}

(async function main() {
  auth = await api.getAuth();
  rec = (await chrome.storage.local.get("rec")).rec;
  if (auth) loadUsage();
  render();
  chrome.storage.onChanged.addListener((c, area) => {
    if (area !== "local") return;
    if (c.rec) { rec = c.rec.newValue; render(); }
    if (c.auth) { auth = c.auth.newValue ?? null; render(); }
  });
  window.setInterval(() => { if (view === "codigo" && $("#reenviar")) { const s = Math.ceil((resendAt - Date.now()) / 1000); if (s >= -1 && s <= 60) { const el = $("#reenviar")!; if (s > 0) el.textContent = `Reenviar em 0:${String(s).padStart(2, "0")}`; else if (!$("#reenvia")) render(); } } }, 1000);
})();
