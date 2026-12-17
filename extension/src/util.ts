// Funções puras do popup, separadas para ter teste (#214). Sem chrome.* e sem DOM.

/** Plataforma da aba pela URL. `ok` diz se dá para gravar (http/https). */
/** Teams no navegador: os endereços antigos e o novo teams.cloud.microsoft (#396). */
const ehTeams = (h: string) =>
  h === "teams.microsoft.com" || h === "teams.live.com" || h === "teams.cloud.microsoft" || h.endsWith(".teams.cloud.microsoft");

export function detectPlatform(url: string): { ok: boolean; name: string } {
  try {
    const u = new URL(url);
    if (u.hostname === "meet.google.com") return { ok: true, name: "Google Meet" };
    if (ehTeams(u.hostname)) return { ok: true, name: "Microsoft Teams" };
    if (u.hostname === "zoom.us" || u.hostname.endsWith(".zoom.us")) return { ok: true, name: "Zoom" };
    return { ok: /^https?:$/.test(u.protocol), name: u.hostname };
  } catch { return { ok: false, name: "" }; }
}

/** Tempo de gravação sempre como HH:MM:SS. */
export const fmtTime = (ms: number) => {
  const s = Math.floor(ms / 1000);
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60;
  const p = (n: number) => String(n).padStart(2, "0");
  return `${p(h)}:${p(m)}:${p(x)}`;
};
