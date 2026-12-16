// Pílula flutuante na página da reunião (Meet/Teams/Zoom web). Sai num arquivo único: só importa
// módulos sem imports usados por mais ninguém (o Vite os embute aqui).
import { avisoCota } from "./cota";

interface Rec { status: string; tabId: number; startedAt: number; accumulatedMs: number; semSom?: boolean; cotaMs?: number }
// Igual a MSG_SEM_SOM em types.ts (types.ts é usado pelo popup e pelo service worker, então não entra aqui).
const MSG_SEM_SOM = "Não estamos ouvindo nada. Confira se o som da reunião está ligado.";

let tabId: number | null = null;
let rec: Rec | undefined;
let host: HTMLElement | null = null;
let timeEl: HTMLElement | null = null;
let labelEl: HTMLElement | null = null;
let cotaEl: HTMLElement | null = null;
let timer: number | undefined;

const fmt = (ms: number) => {
  const s = Math.floor(ms / 1000), p = (n: number) => String(n).padStart(2, "0");
  return s >= 3600 ? `${p(Math.floor(s / 3600))}:${p(Math.floor((s % 3600) / 60))}:${p(s % 60)}` : `${p(Math.floor(s / 60))}:${p(s % 60)}`;
};

const PILL_CSS = `
:host{all:initial}
.pill{position:fixed;top:64px;right:16px;z-index:2147483647;display:flex;align-items:center;gap:10px;
 padding:8px 10px 8px 12px;border-radius:22px;background:#0E1A2B;border:1px solid #2A3B55;color:#fff;
 font:600 14px/1 Inter,system-ui,sans-serif;box-shadow:0 10px 24px rgba(0,0,0,.35);user-select:none}
.dot{width:10px;height:10px;border-radius:50%;background:#DC2626;box-shadow:0 0 0 4px rgba(220,38,38,.3);animation:p 1.4s infinite}
.paused .dot{animation:none;background:#8FA0B5;box-shadow:none}
.t{color:#C3CEDC;font-variant-numeric:tabular-nums}
button{all:unset;cursor:pointer;width:28px;height:28px;border-radius:50%;background:#DC2626;display:grid;place-items:center}
button:focus-visible{outline:2px solid #8FB1F7}
button i{width:10px;height:10px;background:#fff;border-radius:2px}
@keyframes p{50%{opacity:.5}}
.avisos{position:fixed;top:112px;right:16px;z-index:2147483647;display:flex;flex-direction:column;align-items:flex-end;gap:8px}
.aviso{max-width:260px;padding:10px 12px;border-radius:12px;background:#FEF3C7;border:1px solid #F5D98B;color:#7C3F06;
 font:500 13px/1.4 Inter,system-ui,sans-serif;box-shadow:0 10px 24px rgba(0,0,0,.25)}
.aviso[hidden]{display:none}`;

function mount() {
  if (host) return;
  host = document.createElement("div");
  const root = host.attachShadow({ mode: "closed" });
  root.innerHTML = `<style>${PILL_CSS}</style><div class="pill" role="status"><span class="dot"></span>
   <span class="l">Ouvira gravando</span><span class="t">00:00</span>
   <button title="Parar" aria-label="Parar"><i></i></button></div>
   <div class="avisos"><div class="aviso som" role="alert" hidden>${MSG_SEM_SOM}</div>
   <div class="aviso cota" role="status" aria-live="polite" hidden></div></div>`;
  timeEl = root.querySelector(".t");
  labelEl = root.querySelector(".l");
  cotaEl = root.querySelector(".cota");
  root.querySelector("button")!.addEventListener("click", () => chrome.runtime.sendMessage({ to: "background", type: "stop" }));
  document.documentElement.appendChild(host);
  host.dataset.ouvira = "pill";
  (host as unknown as { _root: ShadowRoot })._root = root;
}
function unmount() { host?.remove(); host = null; window.clearInterval(timer); timer = undefined; }

function render() {
  const live = rec && (rec.status === "recording" || rec.status === "paused") && rec.tabId === tabId;
  if (!live || !rec) return unmount();
  mount();
  const root = (host as unknown as { _root: ShadowRoot })._root;
  root.querySelector(".pill")!.classList.toggle("paused", rec.status === "paused");
  if (labelEl) labelEl.textContent = rec.status === "paused" ? "Ouvira pausada" : "Ouvira gravando";
  (root.querySelector(".som") as HTMLElement).hidden = !(rec.semSom && rec.status === "recording");
  const tick = () => {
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
  rec = (await chrome.storage.local.get("rec")).rec;
  render();
  chrome.storage.onChanged.addListener((c, area) => {
    if (area === "local" && c.rec) { rec = c.rec.newValue; render(); }
  });
}
init();
