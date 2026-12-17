// Pílula flutuante na página da reunião (Meet/Teams/Zoom web). Arquivo isolado: só importa
// módulos que nenhum outro arquivo da extensão importa (o Vite os embute no content.js).
import { anuncioDoEstado, estadoDaPilula } from "./pilula-estado";
import { BARRAS, barrasAcesas } from "./pilula-medidor";
import { avisoCota } from "./cota";
import { AvisoAoSair, deveAvisarAoSair } from "./aviso-saida";
import { ligacaoViva } from "./pilula-orfa";
import { Arraste, CHAVE_POSICOES, gravarPosicao, lerPosicao, limitar, plataformaDaPagina, type Ponto } from "./pilula-posicao";
import { CHAVE_RECOLHIDA, JANELA_DUPLO_CLIQUE_MS, atributosDaPilula, cliqueExpande, gravarRecolhida, lerRecolhida, rotuloRecolher } from "./pilula-recolhida";
import { CHAVE_FALANTES, LinhaDoTempo, quemFala } from "./falantes";

interface Rec { status: string; tabId: number; startedAt: number; accumulatedMs: number; semSom?: boolean; cotaMs?: number }
// Igual a MSG_SEM_SOM em types.ts (types.ts é importado por outros arquivos, então fica copiado aqui).
const MSG_SEM_SOM = "Não estamos ouvindo nada. Confira se o som da reunião está ligado.";

let tabId: number | null = null;
let rec: Rec | undefined;
let host: HTMLElement | null = null;
let timeEl: HTMLElement | null = null;
let labelEl: HTMLElement | null = null;
let pausarEl: HTMLButtonElement | null = null;
let barrasEl: HTMLElement[] = [];
let cotaEl: HTMLElement | null = null;
let timer: number | undefined;
let pillEl: HTMLElement | null = null;
let avisosEl: HTMLElement | null = null;
let anuncioEl: HTMLElement | null = null; // #367: região viva só para a troca de estado
let ultimoAnuncio: string | null = null;
let posicao: Ponto | null = null; // null = canto padrão (topo, à direita)
let recolhida = false; // #310: só o ponto e o tempo à vista
let expandiuEm = 0;
const plataforma = plataformaDaPagina(location.hostname);
// Fechar ou recarregar a aba gravando pede confirmação ao navegador (#270).
const avisoAoSair = new AvisoAoSair(window);

/** #368: sem ligação com a extensão (atualizada ou recarregada), a pílula e o aviso ao sair vão embora. */
function desligar() {
  rec = undefined;
  pararDeLerFalantes();
  avisoAoSair.sincronizar(false);
  unmount();
}
/** Manda ao background sem erro no console da página quando a ligação já caiu. */
function enviar(m: { to: "background"; type: string }) {
  if (!ligacaoViva(chrome.runtime)) return desligar();
  try { void chrome.runtime.sendMessage(m).catch(() => { if (!ligacaoViva(chrome.runtime)) desligar(); }); }
  catch { desligar(); }
}

const fmt = (ms: number) => {
  const s = Math.floor(ms / 1000), p = (n: number) => String(n).padStart(2, "0");
  return s >= 3600 ? `${p(Math.floor(s / 3600))}:${p(Math.floor((s % 3600) / 60))}:${p(s % 60)}` : `${p(Math.floor(s / 60))}:${p(s % 60)}`;
};

const PILL_CSS = `
:host{all:initial}
.pill{position:fixed;top:64px;right:16px;z-index:2147483647;display:flex;align-items:center;gap:10px;
 padding:8px 10px 8px 12px;border-radius:22px;background:#0E1A2B;border:1px solid #2A3B55;color:#fff;
 font:600 14px/1 Inter,system-ui,sans-serif;box-shadow:0 10px 24px rgba(0,0,0,.35);user-select:none;
 cursor:grab;touch-action:none}
.pill.arrastando{cursor:grabbing;box-shadow:0 16px 32px rgba(0,0,0,.45);opacity:.92}
.dot{width:10px;height:10px;border-radius:50%;background:#DC2626;box-shadow:0 0 0 4px rgba(220,38,38,.3);animation:p 1.4s infinite}
.paused .dot{animation:none;background:#8FA0B5;box-shadow:none}
.medidor{display:flex;align-items:flex-end;gap:2px;height:14px}
.medidor i{width:3px;border-radius:1px;background:#2A3B55;transition:background .12s}
.medidor i:nth-child(1){height:5px}.medidor i:nth-child(2){height:8px}.medidor i:nth-child(3){height:11px}.medidor i:nth-child(4){height:14px}
.medidor i.on{background:#CFE0F2}
.paused .medidor i{background:#2A3B55}
button.recolher{width:22px;height:22px;background:transparent}
button.recolher:hover{background:#2A3B55}
button.recolher i{width:6px;height:6px;background:none;border-radius:0;border-right:2px solid #C3CEDC;border-bottom:2px solid #C3CEDC;transform:rotate(-45deg);margin-left:-2px}
.t{color:#C3CEDC;font-variant-numeric:tabular-nums}
.pill.recolhida{gap:8px;padding:8px 12px;cursor:pointer}
.pill.recolhida .l,.pill.recolhida .medidor,.pill.recolhida button{display:none}
.pill:focus-visible{outline:2px solid #8FB1F7}
button{all:unset;cursor:pointer;width:28px;height:28px;border-radius:50%;background:#DC2626;display:grid;place-items:center}
button:focus-visible{outline:2px solid #8FB1F7}
button i{width:10px;height:10px;background:#fff;border-radius:2px}
button.pausar{background:#2A3B55}
button.pausar i{width:10px;height:12px;background:none;border-radius:0;border-left:3px solid #fff;border-right:3px solid #fff;box-sizing:border-box}
.paused button.pausar i{width:0;height:0;border-style:solid;border-width:6px 0 6px 10px;border-color:transparent transparent transparent #fff;margin-left:2px}
@keyframes p{50%{opacity:.5}}
.avisos{position:fixed;top:112px;right:16px;z-index:2147483647;display:flex;flex-direction:column;align-items:flex-end;gap:8px}
.aviso{max-width:260px;padding:10px 12px;border-radius:12px;background:#FEF3C7;border:1px solid #F5D98B;color:#7C3F06;
 font:500 13px/1.4 Inter,system-ui,sans-serif;box-shadow:0 10px 24px rgba(0,0,0,.25)}
.aviso[hidden]{display:none}
.sr{position:fixed;width:1px;height:1px;overflow:hidden;clip:rect(0 0 0 0);white-space:nowrap}`;

function mount() {
  if (host) return;
  host = document.createElement("div");
  const root = host.attachShadow({ mode: "closed" });
  root.innerHTML = `<style>${PILL_CSS}</style><div class="pill" role="group" aria-label="Gravação da Ouvira"
   title="Arraste para mudar de lugar. Duplo clique volta ao canto."><span class="dot"></span>
   <span class="l">Ouvira gravando</span><span class="medidor" aria-hidden="true">${"<i></i>".repeat(BARRAS)}</span><span class="t">00:00</span>
   <button class="pausar" title="Pausar" aria-label="Pausar"><i></i></button>
   <button class="parar" title="Parar" aria-label="Parar"><i></i></button>
   <button class="recolher" title="Recolher" aria-label="Recolher"><i></i></button></div>
   <div class="avisos"><div class="aviso som" role="alert" hidden>${MSG_SEM_SOM}</div>
   <div class="aviso cota" role="status" aria-live="polite" hidden></div></div>
   <div class="sr" aria-live="polite" aria-atomic="true"></div>`;
  timeEl = root.querySelector(".t");
  labelEl = root.querySelector(".l");
  cotaEl = root.querySelector(".cota");
  root.querySelector(".parar")!.addEventListener("click", () => enviar({ to: "background", type: "stop" }));
  pausarEl = root.querySelector(".pausar");
  // Mesma mensagem que o popup usa; o background atualiza o "rec" e tudo se redesenha.
  pausarEl!.addEventListener("click", () => {
    if (rec) enviar({ to: "background", type: estadoDaPilula(rec.status).acao });
  });
  root.querySelector(".recolher")!.addEventListener("click", () => mudarRecolhida(true));
  barrasEl = Array.from(root.querySelectorAll<HTMLElement>(".medidor i"));
  pillEl = root.querySelector(".pill");
  avisosEl = root.querySelector(".avisos");
  anuncioEl = root.querySelector(".sr");
  ligarArraste(pillEl!);
  // Recolhida, a pílula vira o botão de expandir também pelo teclado.
  pillEl!.addEventListener("keydown", (e) => {
    if (recolhida && (e.key === "Enter" || e.key === " ")) { e.preventDefault(); mudarRecolhida(false); }
  });
  document.documentElement.appendChild(host);
  host.dataset.ouvira = "pill";
  (host as unknown as { _root: ShadowRoot })._root = root;
  aplicarRecolhida();
}
function unmount() { host?.remove(); host = null; pillEl = null; pausarEl = null; avisosEl = null; anuncioEl = null; ultimoAnuncio = null; barrasEl = []; window.clearInterval(timer); timer = undefined; }

// Medidor (#253): acende as barrinhas conforme o nível que o background repassa. Pausada, fica parada.
function mostrarNivel(rms: number) {
  if (rec?.status !== "recording") return;
  const n = barrasAcesas(rms);
  barrasEl.forEach((b, i) => b.classList.toggle("on", i < n));
}
chrome.runtime.onMessage.addListener((m: { to?: string; type?: string; nivel?: number }) => {
  if (m?.to === "content" && m.type === "nivel" && typeof m.nivel === "number") mostrarNivel(m.nivel);
});

// --- Arraste (#211) ---
const janela = () => ({ w: document.documentElement.clientWidth || window.innerWidth, h: window.innerHeight });
const tamanho = (el: HTMLElement) => { const r = el.getBoundingClientRect(); return { w: r.width, h: r.height }; };

function aplicarPosicao() {
  if (!pillEl) return;
  if (!posicao) {
    pillEl.style.left = pillEl.style.top = pillEl.style.right = "";
    if (avisosEl) avisosEl.style.top = avisosEl.style.right = avisosEl.style.bottom = "";
    return;
  }
  const t = tamanho(pillEl), j = janela();
  const p = limitar(posicao, t, j);
  pillEl.style.left = `${p.x}px`;
  pillEl.style.top = `${p.y}px`;
  pillEl.style.right = "auto";
  posicionarAvisos(p, t, j);
}

// Os avisos (sem som e cota) andam com a pílula: logo abaixo dela, alinhados pela direita,
// ou logo acima quando a pílula está perto do pé da janela.
const ESPACO_AVISOS = 120;
function posicionarAvisos(p: Ponto, t: { w: number; h: number }, j: { w: number; h: number }) {
  if (!avisosEl) return;
  avisosEl.style.right = `${Math.max(8, j.w - (p.x + t.w))}px`;
  if (p.y + t.h + 8 + ESPACO_AVISOS <= j.h) {
    avisosEl.style.top = `${p.y + t.h + 8}px`;
    avisosEl.style.bottom = "auto";
  } else {
    avisosEl.style.top = "auto";
    avisosEl.style.bottom = `${j.h - p.y + 8}px`;
  }
}

// --- Recolher (#310) ---
function aplicarRecolhida() {
  if (!pillEl) return;
  pillEl.classList.toggle("recolhida", recolhida);
  const rotulo = rotuloRecolher(recolhida);
  const botao = pillEl.querySelector<HTMLElement>(".recolher");
  if (botao) { botao.title = rotulo; botao.setAttribute("aria-label", rotulo); }
  const a = atributosDaPilula(recolhida);
  pillEl.setAttribute("role", a.role);
  pillEl.setAttribute("aria-label", a.label);
  if (a.tabIndex === null) pillEl.removeAttribute("tabindex"); else pillEl.tabIndex = a.tabIndex;
  pillEl.title = a.title;
  // O tamanho mudou: a pílula e os avisos se reajustam à posição guardada.
  aplicarPosicao();
}

async function mudarRecolhida(r: boolean) {
  const focoNaPilula = !r && pillEl?.matches(":focus");
  recolhida = r;
  if (!r) expandiuEm = Date.now();
  aplicarRecolhida();
  if (r) pillEl?.focus();
  else if (focoNaPilula) pillEl?.querySelector<HTMLElement>(".recolher")?.focus();
  const atual = (await chrome.storage.local.get(CHAVE_RECOLHIDA))[CHAVE_RECOLHIDA];
  await chrome.storage.local.set({ [CHAVE_RECOLHIDA]: gravarRecolhida(atual, plataforma, r) });
}

async function salvarPosicao(p: Ponto | null) {
  const atual = (await chrome.storage.local.get(CHAVE_POSICOES))[CHAVE_POSICOES];
  await chrome.storage.local.set({ [CHAVE_POSICOES]: gravarPosicao(atual, plataforma, p) });
}

function ligarArraste(el: HTMLElement) {
  let arraste: Arraste | null = null;
  el.addEventListener("pointerdown", (e) => {
    // O botão de parar continua sendo só um botão.
    if (e.button !== 0 || (e.target as Element).closest("button")) return;
    const r = el.getBoundingClientRect();
    arraste = new Arraste({ x: e.clientX, y: e.clientY }, { x: r.left, y: r.top });
    el.setPointerCapture(e.pointerId);
  });
  el.addEventListener("pointermove", (e) => {
    const p = arraste?.mover({ x: e.clientX, y: e.clientY });
    if (!p) return;
    el.classList.add("arrastando");
    posicao = limitar(p, tamanho(el), janela());
    aplicarPosicao();
  });
  const soltar = (e: PointerEvent) => {
    if (!arraste) return;
    const arrastou = arraste.arrastando;
    arraste = null;
    if (cliqueExpande(recolhida, arrastou, !!(e.target as Element).closest("button"))) void mudarRecolhida(false);
    el.classList.remove("arrastando");
    if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId);
    if (arrastou && posicao) void salvarPosicao(posicao);
  };
  el.addEventListener("pointerup", soltar);
  el.addEventListener("pointercancel", soltar);
  el.addEventListener("dblclick", (e) => {
    // O primeiro clique de um duplo clique já expandiu a pílula recolhida: não volta ao canto.
    if ((e.target as Element).closest("button") || recolhida || Date.now() - expandiuEm < JANELA_DUPLO_CLIQUE_MS) return;
    posicao = null;
    aplicarPosicao();
    void salvarPosicao(null);
  });
}
// Janela menor: a pílula volta para dentro dela (a posição guardada não muda).
window.addEventListener("resize", aplicarPosicao);

// --- Quem fala (#471): no Meet, enquanto grava nesta aba, anota quem o Meet mostra falando ---
const LER_FALANTES_MS = 250;
const GUARDAR_FALANTES_MS = 2000;
let linha: LinhaDoTempo | null = null;
let carregandoLinha = false;
let lendoFalantes: number | undefined;
let guardouFalantesEm = 0;
const gravandoAqui = () => plataforma === "meet" && !!rec && rec.tabId === tabId && (rec.status === "recording" || rec.status === "paused");
/** O tempo do áudio, que é o do cronômetro: sem o tempo em pausa. */
const msDoAudio = (r: Rec) => r.accumulatedMs + (r.status === "recording" ? Date.now() - r.startedAt : 0);
function guardarFalantes() {
  if (!linha || !ligacaoViva(chrome.runtime)) return;
  guardouFalantesEm = Date.now();
  void chrome.storage.local.set({ [CHAVE_FALANTES]: linha.turnos() }).catch(() => {});
}
function pararDeLerFalantes() { window.clearInterval(lendoFalantes); lendoFalantes = undefined; }
function lerFalantes() {
  if (!linha || rec?.status !== "recording") return;
  let nomes: string[] = [];
  try { nomes = quemFala(document); } catch { /* o Meet mudou a tela: segue sem nomes */ }
  linha.marcar(nomes, msDoAudio(rec));
  if (Date.now() - guardouFalantesEm >= GUARDAR_FALANTES_MS) guardarFalantes();
}
async function acompanharFalantes() {
  if (!gravandoAqui()) {
    // Parou (ou a gravação não é desta aba): fecha os trechos abertos, guarda pela última vez e esquece.
    pararDeLerFalantes();
    if (linha) { linha.fechar(); guardarFalantes(); linha = null; }
    return;
  }
  if (!linha) {
    // Página recarregada no meio: segue do que ficou guardado. Gravação nova começa vazia (o background limpa).
    if (carregandoLinha) return;
    carregandoLinha = true;
    try {
      const g = (await chrome.storage.local.get(CHAVE_FALANTES))[CHAVE_FALANTES];
      if (!linha) linha = new LinhaDoTempo(Array.isArray(g) ? g : []);
    } catch { return; } finally { carregandoLinha = false; }
    if (!gravandoAqui()) return void acompanharFalantes();
  }
  if (rec!.status === "paused") { pararDeLerFalantes(); linha!.fechar(); guardarFalantes(); return; }
  if (lendoFalantes === undefined) lendoFalantes = window.setInterval(lerFalantes, LER_FALANTES_MS);
}

function render() {
  void acompanharFalantes();
  const live = deveAvisarAoSair(rec?.status, rec?.tabId, tabId);
  avisoAoSair.sincronizar(live);
  if (!live || !rec) return unmount();
  mount();
  const root = (host as unknown as { _root: ShadowRoot })._root;
  const e = estadoDaPilula(rec.status);
  root.querySelector(".pill")!.classList.toggle("paused", e.pausado);
  if (labelEl && labelEl.textContent !== e.texto) labelEl.textContent = e.texto;
  const anuncio = anuncioDoEstado(ultimoAnuncio, e.texto);
  if (anuncio && anuncioEl) anuncioEl.textContent = anuncio;
  ultimoAnuncio = e.texto;
  if (pausarEl) { pausarEl.title = e.rotulo; pausarEl.setAttribute("aria-label", e.rotulo); }
  (root.querySelector(".som") as HTMLElement).hidden = !(rec.semSom && rec.status === "recording");
  const tick = () => {
    if (!ligacaoViva(chrome.runtime)) return desligar();
    if (!rec) return;
    const gravado = rec.accumulatedMs + (rec.status === "recording" ? Date.now() - rec.startedAt : 0);
    if (timeEl) timeEl.textContent = fmt(gravado);
    // #215: só troca o texto quando ele muda, para o leitor de tela não repetir a cada segundo.
    const aviso = avisoCota(rec.cotaMs, gravado);
    if (cotaEl && cotaEl.textContent !== (aviso ?? "")) { cotaEl.textContent = aviso ?? ""; cotaEl.hidden = !aviso; }
  };
  tick();
  window.clearInterval(timer);
  timer = window.setInterval(tick, 1000);
}

async function init() {
  const r = await chrome.runtime.sendMessage({ to: "background", type: "whoami" });
  tabId = r?.tabId ?? null;
  const guardado = await chrome.storage.local.get(["rec", CHAVE_POSICOES, CHAVE_RECOLHIDA]);
  rec = guardado.rec;
  posicao = lerPosicao(guardado[CHAVE_POSICOES], plataforma);
  recolhida = lerRecolhida(guardado[CHAVE_RECOLHIDA], plataforma);
  render();
  chrome.storage.onChanged.addListener((c, area) => {
    if (area !== "local") return;
    if (c[CHAVE_POSICOES]) { posicao = lerPosicao(c[CHAVE_POSICOES].newValue, plataforma); aplicarPosicao(); }
    if (c[CHAVE_RECOLHIDA]) {
      const r = lerRecolhida(c[CHAVE_RECOLHIDA].newValue, plataforma);
      if (r !== recolhida) { recolhida = r; aplicarRecolhida(); }
    }
    if (c.rec) { rec = c.rec.newValue; render(); }
  });
}
init();
