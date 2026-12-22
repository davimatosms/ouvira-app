import { BASE, expireSession, getToken, stepNumber } from "./api";
import type { Live, LiveSegment } from "./types";

type RawStatus = { status: Live["status"]; step: string | null; progress: number; queuePosition?: number | null; etaText?: string | null; errorCode?: string | null };
type Handlers = {
  status: (e: Live) => void;
  segment?: (s: LiveSegment) => void;
  paused?: (paused: boolean) => void;
  notes?: (n: { notesMd: string; updatedAt: string | null }) => void;
};

const toLive = (p: RawStatus): Live => ({
  status: p.status, step: stepNumber(p.step), progress: Math.min(1, Math.max(0, (p.progress ?? 0) / 100)),
  queuePosition: p.queuePosition ?? undefined, etaText: p.etaText ?? undefined, errorCode: p.errorCode || undefined,
});

/**
 * Lê `GET /api/meetings/{id}/events` (SSE). EventSource não manda Authorization, então lemos o stream com fetch e
 * interpretamos as linhas `event:` e `data:`. Eventos: `status` (sempre), e `live.segment`, `live.notes` e `live.paused`
 * enquanto a reunião está ao vivo. Reconecta com espera crescente até a reunião chegar em DONE/FAILED. Devolve a função que cancela.
 */
function stream(id: string, on: Handlers): () => void {
  const ctrl = new AbortController();
  let tries = 0;

  /** Devolve true quando a reunião terminou (DONE/FAILED) e o stream pode parar. */
  function handle(name: string, data: string): boolean {
    let p;
    try {
      p = JSON.parse(data);
    } catch {
      return false; // linha que não é JSON: ignora
    }
    if (name === "live.segment") {
      on.segment?.({ id: String(p.id), startMs: p.startMs ?? 0, endMs: p.endMs ?? 0, text: p.text ?? "" });
      return false;
    }
    if (name === "live.paused") {
      on.paused?.(Boolean(p.paused));
      return false;
    }
    if (name === "live.notes") {
      on.notes?.({ notesMd: p.notesMd ?? "", updatedAt: p.updatedAt ?? null });
      return false;
    }
    if (name !== "status" && name !== "message") return false;
    tries = 0;
    on.status(toLive(p as RawStatus));
    return p.status === "DONE" || p.status === "FAILED";
  }

  async function run() {
    while (!ctrl.signal.aborted && tries < 8) {
      try {
        const res = await fetch(`${BASE}/api/meetings/${encodeURIComponent(id)}/events`, {
          headers: { Accept: "text/event-stream", Authorization: `Bearer ${getToken() ?? ""}` },
          signal: ctrl.signal,
        });
        if (res.status === 401) return expireSession();
        if (res.status === 404) return;
        if (!res.ok || !res.body) throw new Error(String(res.status));
        const reader = res.body.getReader();
        const dec = new TextDecoder();
        let buf = "";
        for (;;) {
          const { value, done } = await reader.read();
          if (done) break;
          buf += dec.decode(value, { stream: true }).replace(/\r\n/g, "\n");
          let i: number;
          while ((i = buf.indexOf("\n\n")) >= 0) {
            const lines = buf.slice(0, i).split("\n");
            buf = buf.slice(i + 2);
            const name = lines.find((l) => l.startsWith("event:"))?.slice(6).trim() || "message";
            const data = lines.filter((l) => l.startsWith("data:")).map((l) => l.slice(5).trimStart()).join("\n");
            if (data && handle(name, data)) return;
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

/** Andamento da reunião (fila e processamento). */
export function watchMeeting(id: string, onEvent: (e: Live) => void): () => void {
  return stream(id, { status: onEvent });
}

/** Reunião ao vivo: status, trechos novos da transcrição e notas. */
export function watchLive(id: string, on: Handlers): () => void {
  return stream(id, on);
}
