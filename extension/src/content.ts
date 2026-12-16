// Pílula flutuante na página da reunião (Meet/Teams/Zoom web). Arquivo isolado: só importa
// módulos que nenhum outro arquivo da extensão importa (o Vite os embute no content.js).
import { estadoDaPilula } from "./pilula-estado";
import { BARRAS, barrasAcesas } from "./pilula-medidor";
import { Arraste, CHAVE_POSICOES, gravarPosicao, lerPosicao, limitar, plataformaDaPagina, type Ponto } from "./pilula-posicao";

interface Rec { status: string; tabId: number; startedAt: number; accumulatedMs: number; semSom?: boolean }
// Igual a MSG_SEM_SOM em types.ts (types.ts é importado por outros arquivos, então fica copiado aqui).
const MSG_SEM_SOM = "Não estamos ouvindo nada. Confira se o som da reunião está ligado.";

let tabId: number | null = null;
let rec: Rec | undefined;
let host: HTMLElement | null = null;
let timeEl: HTMLElement | null = null;
let labelEl: HTMLElement | null = null;
let pausarEl: HTMLButtonElement | null = null;
let barrasEl: HTMLElement[] = [];
let timer: number | undefined;
let pillEl: HTMLElement | null = null;
let posicao: Ponto | null = null; // null = canto padrão (topo, à direita)
const plataforma = plataformaDaPagina(location.hostname);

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
.t{color:#C3CEDC;font-variant-numeric:tabular-nums}
button{all:unset;cursor:pointer;width:28px;height:28px;border-radius:50%;background:#DC2626;display:grid;place-items:center}
button:focus-visible{outline:2px solid #8FB1F7}
button i{width:10px;height:10px;background:#fff;border-radius:2px}
button.pausar{background:#2A3B55}
button.pausar i{width:10px;height:12px;background:none;border-radius:0;border-left:3px solid #fff;border-right:3px solid #fff;box-sizing:border-box}
.paused button.pausar i{width:0;height:0;border-style:solid;border-width:6px 0 6px 10px;border-color:transparent transparent transparent #fff;margin-left:2px}
@keyframes p{50%{opacity:.5}}
.aviso{position:fixed;top:112px;right:16px;z-index:2147483647;max-width:260px;padding:10px 12px;border-radius:12px;
 background:#FEF3C7;border:1px solid #F5D98B;color:#7C3F06;font:500 13px/1.4 Inter,system-ui,sans-serif;
 box-shadow:0 10px 24px rgba(0,0,0,.25)}
.aviso[hidden]{display:none}`;

function mount() {
  if (host) return;
  host = document.createElement("div");
  const root = host.attachShadow({ mode: "closed" });
  root.innerHTML = `<style>${PILL_CSS}</style><div class="pill" role="status"
   title="Arraste para mudar de lugar. Duplo clique volta ao canto."><span class="dot"></span>
   <span class="l">Ouvira gravando</span><span class="medidor" aria-hidden="true">${"<i></i>".repeat(BARRAS)}</span><span class="t">00:00</span>
   <button class="pausar" title="Pausar" aria-label="Pausar"><i></i></button>
   <button class="parar" title="Parar" aria-label="Parar"><i></i></button></div>
   <div class="aviso" role="alert" hidden>${MSG_SEM_SOM}</div>`;
  timeEl = root.querySelector(".t");
  labelEl = root.querySelector(".l");
  root.querySelector(".parar")!.addEventListener("click", () => chrome.runtime.sendMessage({ to: "background", type: "stop" }));
  pausarEl = root.querySelector(".pausar");
  // Mesma mensagem que o popup usa; o background atualiza o "rec" e tudo se redesenha.
  pausarEl!.addEventListener("click", () => {
    if (rec) chrome.runtime.sendMessage({ to: "background", type: estadoDaPilula(rec.status).acao });
  });
  barrasEl = Array.from(root.querySelectorAll<HTMLElement>(".medidor i"));
  pillEl = root.querySelector(".pill");
  ligarArraste(pillEl!);
  document.documentElement.appendChild(host);
  host.dataset.ouvira = "pill";
  (host as unknown as { _root: ShadowRoot })._root = root;
  aplicarPosicao();
}
function unmount() { host?.remove(); host = null; pillEl = null; pausarEl = null; barrasEl = []; window.clearInterval(timer); timer = undefined; }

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
  if (!posicao) { pillEl.style.left = pillEl.style.top = pillEl.style.right = ""; return; }
  const p = limitar(posicao, tamanho(pillEl), janela());
  pillEl.style.left = `${p.x}px`;
  pillEl.style.top = `${p.y}px`;
  pillEl.style.right = "auto";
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
    el.classList.remove("arrastando");
    if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId);
    if (arrastou && posicao) void salvarPosicao(posicao);
  };
  el.addEventListener("pointerup", soltar);
  el.addEventListener("pointercancel", soltar);
  el.addEventListener("dblclick", (e) => {
    if ((e.target as Element).closest("button")) return;
    posicao = null;
    aplicarPosicao();
    void salvarPosicao(null);
  });
}
// Janela menor: a pílula volta para dentro dela (a posição guardada não muda).
window.addEventListener("resize", aplicarPosicao);

function render() {
  const live = rec && (rec.status === "recording" || rec.status === "paused") && rec.tabId === tabId;
  if (!live || !rec) return unmount();
  mount();
  const root = (host as unknown as { _root: ShadowRoot })._root;
  const e = estadoDaPilula(rec.status);
  root.querySelector(".pill")!.classList.toggle("paused", e.pausado);
  if (labelEl) labelEl.textContent = e.texto;
  if (pausarEl) { pausarEl.title = e.rotulo; pausarEl.setAttribute("aria-label", e.rotulo); }
  (root.querySelector(".aviso") as HTMLElement).hidden = !(rec.semSom && rec.status === "recording");
  const tick = () => { if (timeEl && rec) timeEl.textContent = fmt(rec.accumulatedMs + (rec.status === "recording" ? Date.now() - rec.startedAt : 0)); };
  tick();
  window.clearInterval(timer);
  timer = window.setInterval(tick, 1000);
}

async function init() {
  const r = await chrome.runtime.sendMessage({ to: "background", type: "whoami" });
  tabId = r?.tabId ?? null;
  const guardado = await chrome.storage.local.get(["rec", CHAVE_POSICOES]);
  rec = guardado.rec;
  posicao = lerPosicao(guardado[CHAVE_POSICOES], plataforma);
  render();
  chrome.storage.onChanged.addListener((c, area) => {
    if (area !== "local") return;
    if (c[CHAVE_POSICOES]) { posicao = lerPosicao(c[CHAVE_POSICOES].newValue, plataforma); aplicarPosicao(); }
    if (c.rec) { rec = c.rec.newValue; render(); }
  });
}
init();
