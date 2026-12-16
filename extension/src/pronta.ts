// Reunião pronta (#252): depois de "Parar", o popup acompanha a última reunião enviada e mostra
// "Processando…", "Pronta" ou "Falhou". Só consulta com o popup aberto; o popup fechado não roda nada.

/** Chave em chrome.storage.local com o id (UUID) da última reunião enviada. */
export const CHAVE_ULTIMA_REUNIAO = "ultimaReuniao";
export const CONSULTAR_A_CADA_MS = 10_000;

export type Fase = "processando" | "pronta" | "falhou";
export interface EstadoReuniao { fase: Fase; texto: string; final: boolean }

/** Status da API (QUEUED, LIVE, PROCESSING, DONE, FAILED) para o que o popup mostra. */
export function estadoDaReuniao(status: string | undefined): EstadoReuniao {
  if (status === "DONE") return { fase: "pronta", texto: "Pronta", final: true };
  if (status === "FAILED") return { fase: "falhou", texto: "Falhou", final: true };
  return { fase: "processando", texto: "Processando…", final: false };
}

export const linkDaReuniao = (appUrl: string, id: string) =>
  `${appUrl.replace(/\/+$/, "")}/app/reuniao/?id=${encodeURIComponent(id)}`;

export interface Relogio {
  agendar(fn: () => void, ms: number): unknown;
  cancelar(t: unknown): void;
}
const relogioReal: Relogio = { agendar: (fn, ms) => setTimeout(fn, ms), cancelar: (t) => clearTimeout(t as ReturnType<typeof setTimeout>) };

/**
 * Consulta o status agora e a cada 10 s até ele ser final (Pronta ou Falhou), ou até `parar()`.
 * Uma consulta que falha (rede, API fora) não muda o que aparece: tenta de novo na próxima volta.
 */
export class Acompanhamento {
  private timer: unknown = null;
  private ativo = false;

  constructor(
    private consultar: (id: string) => Promise<string>,
    private aoMudar: (e: EstadoReuniao) => void,
    private relogio: Relogio = relogioReal,
  ) {}

  iniciar(id: string) {
    this.parar();
    this.ativo = true;
    void this.volta(id);
  }

  parar() {
    this.ativo = false;
    if (this.timer !== null) this.relogio.cancelar(this.timer);
    this.timer = null;
  }

  private async volta(id: string) {
    let estado: EstadoReuniao | null = null;
    try { estado = estadoDaReuniao(await this.consultar(id)); } catch { /* tenta de novo daqui a pouco */ }
    if (!this.ativo) return;
    if (estado) this.aoMudar(estado);
    if (estado?.final) { this.ativo = false; return; }
    this.timer = this.relogio.agendar(() => void this.volta(id), CONSULTAR_A_CADA_MS);
  }
}
