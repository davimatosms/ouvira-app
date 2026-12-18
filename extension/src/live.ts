// Notas ao vivo (#141): manda o áudio em trechos enquanto grava, para planos pagos.
// Contrato (api/.../LiveMeetingController): POST /api/meetings/live abre a reunião; cada trecho vai em
// POST /api/meetings/{id}/live/chunks (multipart file + seq + startMs); POST /api/meetings/{id}/live/stop fecha.
// O servidor ignora seq repetido e responde 409 quando o seq pula; aí lemos o próximo esperado em GET /live.
// Pausa (#180): sem trecho por 15 min o servidor fecha a reunião como abandonada, então keepAlive() manda
// POST /live/ping quando faz tempo que nada chega. Se o ao vivo falhou e a gravação inteira subiu do jeito antigo,
// discard() apaga a reunião parcial com DELETE /live, para não ficarem duas.
// Sem imports de chrome.*: roda no documento offscreen e nos testes (node --test).
import { corpoFalantes, type Turno } from "./turnos";

export interface LiveDeps {
  apiUrl: string;
  token: string | null;
  fetch?: typeof fetch;
  sleep?: (ms: number) => Promise<void>;
  now?: () => number;
}

/**
 * Por que o envio ao vivo parou: a reunião foi encerrada (no app), o servidor a fechou por abandono depois de
 * muito tempo sem sinal (#430), ou um erro que reenviar não resolve. Só "encerrada" para a gravação daqui.
 */
export type LiveLost = { reason: "encerrada" | "abandonada" | "erro"; message: string };

interface Pending { seq: number; blob: Blob; startMs: number }

const ESPERA_MAX_MS = 15_000;
/** Sem contato com o servidor há este tempo, keepAlive() manda um ping (o servidor fecha em 15 min). */
export const PING_APOS_MS = 60_000;
/**
 * #430: o servidor fecha a reunião depois de 15 min sem sinal e não diz por quê. Se o último contato foi há
 * tanto tempo assim, quem fechou foi o abandono (a internet caiu), não a pessoa no app.
 */
export const SEM_CONTATO_ABANDONO_MS = 10 * 60_000;
export const MSG_ABANDONADA =
  "Ficamos muito tempo sem internet e a reunião ao vivo foi fechada. A gravação continua aqui e vai inteira no fim.";

export class LiveUploader {
  /** Próximo seq que o servidor espera (tudo abaixo dele já está salvo). */
  acked = 0;
  lost: LiveLost | null = null;
  /** Chamado quando o envio ao vivo para de vez. */
  onLost: (l: LiveLost) => void = () => {};
  /** Chamado a cada trecho confirmado: (confirmados, total na fila até agora). */
  onProgress: (acked: number, total: number) => void = () => {};

  private nextSeq = 0;
  private queue: Pending[] = [];
  private pumping: Promise<void> | null = null;
  private readonly f: typeof fetch;
  private readonly sleep: (ms: number) => Promise<void>;
  private readonly now: () => number;
  /** Último contato bem-sucedido com o servidor (trecho aceito ou ping). */
  private contato = 0;
  /** A reunião ao vivo já foi fechada ou descartada por nós: não há mais o que manter vivo. */
  private terminou = false;
  /** Token das chamadas. Troca quando a pessoa entra de novo e clica em "Tentar de novo" (#202). */
  private token: string | null;
  /** O ping recebeu 401: o token não vale mais e repetir com ele não adianta, até trocar. */
  private tokenRecusado = false;

  readonly meetingId: string;
  private readonly deps: LiveDeps;

  private constructor(meetingId: string, deps: LiveDeps) {
    this.meetingId = meetingId;
    this.deps = deps;
    this.token = deps.token;
    this.f = deps.fetch ?? ((...a) => fetch(...a));
    this.sleep = deps.sleep ?? ((ms) => new Promise((r) => setTimeout(r, ms)));
    this.now = deps.now ?? Date.now;
    this.contato = this.now();
  }

  /**
   * Abre a reunião ao vivo. Devolve null quando não dá (plano Grátis 402, cota, sem rede, demo):
   * nesse caso a extensão grava como antes e envia tudo no fim.
   */
  static async start(deps: LiveDeps, title: string, type?: string, timeoutMs = 5_000): Promise<LiveUploader | null> {
    if (!deps.apiUrl || !deps.token) return null;
    const f = deps.fetch ?? ((...a) => fetch(...a));
    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), timeoutMs);
    try {
      const res = await f(deps.apiUrl + "/api/meetings/live", {
        method: "POST", signal: ctrl.signal,
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${deps.token}` },
        body: JSON.stringify({ title, type }), // tipo escolhido no popup: o resumo usa o prompt do tipo (#179)
      });
      if (res.status !== 201) return null;
      const body = (await res.json()) as { id: number | string; nextSeq?: number };
      const up = new LiveUploader(String(body.id), deps);
      up.acked = up.nextSeq = body.nextSeq ?? 0;
      return up;
    } catch {
      return null;
    } finally {
      clearTimeout(t);
    }
  }

  get total() { return this.nextSeq; }
  get pending() { return this.queue.length; }

  /** Põe um trecho na fila, em ordem, e dispara o envio. */
  push(blob: Blob, startMs: number) {
    if (this.lost || blob.size === 0) return;
    this.queue.push({ seq: this.nextSeq++, blob, startMs });
    this.pump();
  }

  /** Envia a fila em ordem; um envio de cada vez. */
  private pump(): Promise<void> {
    if (!this.pumping) {
      this.pumping = this.loop().finally(() => { this.pumping = null; });
    }
    return this.pumping;
  }

  private async loop() {
    let espera = 1_000;
    while (this.queue.length && !this.lost) {
      const head = this.queue[0]!;
      let res: Response;
      try {
        res = await this.post(head);
      } catch {
        await this.sleep(espera); // rede caiu: tenta de novo o mesmo trecho
        espera = Math.min(espera * 2, ESPERA_MAX_MS);
        continue;
      }
      if (res.status === 202 || res.ok) {
        espera = 1_000;
        this.contato = this.now();
        const body = (await res.json().catch(() => ({}))) as { nextSeq?: number };
        this.ack(body.nextSeq ?? head.seq + 1);
      } else if (res.status === 409) {
        // Fora de ordem ou reunião encerrada. GET /live diz qual dos dois.
        const ok = await this.resync();
        if (!ok) return;
      } else if (res.status === 429 || res.status >= 500) {
        const ra = Number(res.headers.get("Retry-After"));
        await this.sleep(ra > 0 ? ra * 1000 : espera);
        espera = Math.min(espera * 2, ESPERA_MAX_MS);
      } else {
        this.fail("erro", await mensagem(res, "Não foi possível enviar o áudio ao vivo."));
      }
    }
  }

  private post(p: Pending) {
    const form = new FormData();
    form.append("file", p.blob, `trecho-${p.seq}.webm`);
    form.append("seq", String(p.seq));
    form.append("startMs", String(Math.max(0, Math.round(p.startMs))));
    return this.f(`${this.deps.apiUrl}/api/meetings/${encodeURIComponent(this.meetingId)}/live/chunks`, {
      method: "POST", headers: this.auth(), body: form,
    });
  }

  /** Lê o próximo seq esperado. Falso quando a reunião não está mais ao vivo (parada no app ou abandonada). */
  private async resync(): Promise<boolean> {
    let res: Response;
    try {
      res = await this.f(`${this.deps.apiUrl}/api/meetings/${encodeURIComponent(this.meetingId)}/live`, { headers: this.auth() });
    } catch {
      await this.sleep(1_000);
      return true; // sem rede: o laço tenta o trecho de novo
    }
    if (res.ok) {
      const body = (await res.json()) as { status?: string; nextSeq?: number };
      if (body.status && body.status !== "LIVE") {
        this.fail("encerrada", "A reunião ao vivo foi encerrada no app.");
        return false;
      }
      const next = body.nextSeq ?? this.acked;
      if (this.queue.length && next < this.queue[0]!.seq) {
        // O servidor espera um trecho que já descartamos: não dá para emendar sem buraco.
        this.fail("erro", "O servidor perdeu um trecho do áudio ao vivo.");
        return false;
      }
      const antes = this.queue[0]?.seq;
      this.ack(next);
      if (this.queue[0]?.seq === antes) await this.sleep(1_000); // nada andou: não martela a API
      return true;
    }
    if (res.status === 409 || res.status === 404) {
      this.fail("encerrada", await mensagem(res, "A reunião ao vivo foi encerrada."));
      return false;
    }
    this.fail("erro", await mensagem(res, "Não foi possível conferir a reunião ao vivo."));
    return false;
  }

  private ack(next: number) {
    this.acked = Math.max(this.acked, next);
    while (this.queue.length && this.queue[0]!.seq < this.acked) this.queue.shift();
    this.onProgress(this.acked, this.nextSeq);
  }

  private fail(reason: LiveLost["reason"], message: string) {
    if (this.lost) return;
    if (reason === "encerrada" && this.now() - this.contato >= SEM_CONTATO_ABANDONO_MS) {
      reason = "abandonada"; // #430: não foi a pessoa: a gravação segue aqui e vai inteira no fim
      message = MSG_ABANDONADA;
    }
    this.lost = { reason, message };
    this.queue = [];
    this.onLost(this.lost);
  }

  private auth(): Record<string, string> {
    return this.token ? { Authorization: `Bearer ${this.token}` } : {};
  }

  /**
   * Passa a usar o token novo (login de novo depois de a sessão expirar), nos pings e no descarte (#202).
   * Sem isso, os pings da gravação pendente seguem com o token velho, recebem 401 e o servidor fecha a parcial.
   */
  trocarToken(token: string | null) {
    if (!token || token === this.token) return;
    this.token = token;
    this.tokenRecusado = false;
  }

  /**
   * Chamar de tempos em tempos enquanto grava (inclusive pausado): se nada chegou ao servidor no último minuto,
   * manda POST /live/ping. Continua mesmo depois de uma falha por erro, para a reunião parcial não ser fechada
   * e transcrita antes de ser descartada no fim. Reunião encerrada no app (409/404) vira onLost("encerrada").
   */
  async keepAlive() {
    if (this.terminou || this.tokenRecusado || this.lost?.reason === "encerrada") return;
    if (this.now() - this.contato < PING_APOS_MS) return;
    let res: Response;
    try {
      res = await this.f(`${this.deps.apiUrl}/api/meetings/${encodeURIComponent(this.meetingId)}/live/ping`, {
        method: "POST", headers: this.auth(),
      });
    } catch {
      return; // sem rede: tenta na próxima
    }
    if (res.ok) { this.contato = this.now(); return; }
    if (res.status === 401) { this.tokenRecusado = true; return; } // espera o token novo (trocarToken)
    if (res.status === 409 || res.status === 404) {
      this.terminou = true;
      if (!this.lost) this.fail("encerrada", await mensagem(res, "A reunião ao vivo foi encerrada."));
    }
  }

  /**
   * Apaga a reunião ao vivo parcial (DELETE /live). Usar só depois que a gravação inteira subiu por outro caminho.
   * Devolve falso quando não deu (login expirado, sem rede, já saiu de LIVE): aí o servidor fecha a parcial
   * sozinho depois de 15 min sem sinal, e ela aparece como uma segunda reunião.
   */
  async discard(token: string | null = this.token): Promise<boolean> {
    this.terminou = true;
    this.queue.length = 0; // nada mais sobe depois de apagar (#357)
    try {
      const res = await this.f(`${this.deps.apiUrl}/api/meetings/${encodeURIComponent(this.meetingId)}/live`, {
        method: "DELETE", headers: token ? { Authorization: `Bearer ${token}` } : {},
      });
      return res.ok;
    } catch {
      return false;
    }
  }

  /**
   * Espera a fila esvaziar (até timeoutMs) e fecha a reunião com POST /live/stop, que põe o áudio na fila
   * de transcrição. Devolve o id; lança se não deu, e a extensão envia a gravação inteira do jeito antigo.
   */
  async finish(timeoutMs = 180_000, speakers?: Turno[]): Promise<{ id: string }> {
    const fim = Date.now() + timeoutMs;
    while (this.queue.length && !this.lost) {
      if (Date.now() > fim) throw new Error("A internet não voltou a tempo de enviar o fim da gravação.");
      await Promise.race([this.pump(), this.sleep(1_000)]);
    }
    if (this.lost) throw new Error(this.lost.message);
    for (let tentativa = 0; ; tentativa++) {
      try {
        const res = await this.f(`${this.deps.apiUrl}/api/meetings/${encodeURIComponent(this.meetingId)}/live/stop`, {
          method: "POST", ...comFalantes(this.auth(), speakers),
        });
        // 409 = já saiu de LIVE (parada no app ou abandonada): a reunião já está na fila.
        if (res.ok || res.status === 409) { this.terminou = true; return { id: this.meetingId }; }
        if (res.status < 500 && res.status !== 429) throw new Error(await mensagem(res, "Não foi possível encerrar a reunião."));
      } catch (e) {
        if (Date.now() > fim || (e instanceof Error && !(e instanceof TypeError))) throw e;
      }
      if (Date.now() > fim) throw new Error("Não foi possível encerrar a reunião ao vivo.");
      await this.sleep(Math.min(1_000 * 2 ** tentativa, ESPERA_MAX_MS));
    }
  }
}

/** #471: quem falou vai no corpo do /live/stop, em JSON (#470). Sem trechos, o pedido fica como antes. */
function comFalantes(headers: Record<string, string>, speakers?: Turno[]): { headers: Record<string, string>; body?: string } {
  const body = corpoFalantes(speakers);
  return body ? { headers: { ...headers, "Content-Type": "application/json" }, body } : { headers };
}

/**
 * Envio da gravação inteira quando o ao vivo não fechou (#180). Depois que ela sobe, apaga a reunião ao vivo
 * parcial, para não ficarem duas. Se a inteira não subir, a parcial fica intacta (e o ping continua) para a
 * próxima tentativa, inclusive o "Tentar de novo" do popup.
 */
export async function enviarInteira<T>(subir: () => Promise<T>, parcial: LiveUploader | null, token?: string | null): Promise<T> {
  const r = await subir();
  if (parcial && parcial.lost?.reason !== "encerrada") await parcial.discard(token);
  return r;
}

async function mensagem(res: Response, padrao: string) {
  try { return ((await res.json()) as { message?: string }).message ?? padrao; } catch { return padrao; }
}
