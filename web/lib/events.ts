import { BASE, expireSession, getToken, stepNumber } from "./api";
import type { Live } from "./types";

/**
 * Acompanha `GET /api/meetings/{id}/events` (SSE). EventSource não manda Authorization,
 * então lemos o stream com fetch e interpretamos as linhas `data:`. Reconecta com espera
 * crescente até a reunião chegar em DONE/FAILED. Devolve a função que cancela.
 */
export function watchMeeting(id: string, onEvent: (e: Live) => void): () => void {
  const ctrl = new AbortController();
  let tries = 0;

  async function run() {
    while (!ctrl.signal.aborted && tries < 8) {
      try {
        const res = await fetch(`${BASE}/api/meetings/${encodeURIComponent(id)}/events`, {
          headers: { Accept: "text/event-stream", Authorization: `Bearer ${getToken() ?? ""}` },
          signal: ctrl.signal,
        });
        if (res.status === 401) return expireSession();
        if (res.status === 404 || !res.ok || !res.body) {
          if (res.status === 404) return;
          throw new Error(String(res.status));
        }
        const reader = res.body.getReader();
        const dec = new TextDecoder();
        let buf = "";
        for (;;) {
          const { value, done } = await reader.read();
          if (done) break;
          buf += dec.decode(value, { stream: true }).replace(/\r\n/g, "\n");
          let i: number;
          while ((i = buf.indexOf("\n\n")) >= 0) {
            const block = buf.slice(0, i);
            buf = buf.slice(i + 2);
            const data = block.split("\n").filter((l) => l.startsWith("data:")).map((l) => l.slice(5).trimStart()).join("\n");
            if (!data) continue;
            try {
              const p = JSON.parse(data) as { status: Live["status"]; step: string | null; progress: number; queuePosition?: number | null; etaText?: string | null; errorCode?: string | null };
              tries = 0;
              onEvent({ status: p.status, step: stepNumber(p.step), progress: Math.min(1, Math.max(0, (p.progress ?? 0) / 100)), queuePosition: p.queuePosition ?? undefined, etaText: p.etaText ?? undefined, errorCode: p.errorCode || undefined });
              if (p.status === "DONE" || p.status === "FAILED") return;
            } catch {
              /* linha que não é JSON: ignora */
            }
          }
        }
        // O servidor fechou sem DONE/FAILED (timeout de 30 min): reconecta.
      } catch {
        if (ctrl.signal.aborted) return;
      }
      tries++;
      await new Promise((r) => setTimeout(r, Math.min(15000, 1000 * 2 ** tries)));
    }
  }
  void run();
  return () => ctrl.abort();
}
