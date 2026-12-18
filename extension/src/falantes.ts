// #471: quem o Meet mostra falando enquanto a extensão grava. Vira a linha do tempo `nome + início/fim`
// (em ms do áudio, sem o tempo em pausa) que vai junto com o áudio, no mesmo formato que o robô já manda (#443).
// Arquivo só do content script: o offscreen lê o que ficou no chrome.storage.local (src/turnos.ts).

import type { Turno } from "./turnos"; // só o tipo: nada de turnos.ts entra no content.js

/** Igual a CHAVE_FALANTES em turnos.ts (turnos.ts é importado por outros arquivos, então fica copiado aqui). */
export const CHAVE_FALANTES = "falantes";

/** Um nome que some por mais que isso fecha o trecho (igual ao robô). */
export const SILENCIO_FECHA_MS = 1000;
/** Trecho mínimo, para um nome visto uma vez só não virar um trecho de 0 ms. */
export const TRECHO_MINIMO_MS = 250;
/** Limites da API (#470): até 20000 trechos e nomes de até 200 caracteres. */
export const MAX_TRECHOS = 20_000;
export const MAX_NOME = 200;

/** Mesmo seletor do indicador de fala que o robô usa (GoogleMeetBot.WATCH_SCRIPT). */
export const FALANDO = '.Oaajhc, .HX2H7, .wEsLMd, .OgVli, [data-is-speaking="true"]';

const VOCE = /\s*\((you|você|voce)\)\s*$/i;
const SO_VOCE = /^(you|você|voce)$/i;

/** O nome como vai para a API, sem o "(Você)" do próprio bloco. Null quando não serve como nome. */
export function limparNome(bruto: string | null | undefined): string | null {
  const n = (bruto ?? "").split("\n").map((x) => x.trim()).find((x) => x) ?? "";
  const limpo = n.replace(VOCE, "").trim();
  if (!limpo || SO_VOCE.test(limpo) || limpo.length > MAX_NOME) return null;
  return limpo;
}

interface No { querySelector(s: string): No | null; getAttribute(n: string): string | null; innerText?: string }
interface Raiz { querySelectorAll(s: string): ArrayLike<No> }

/** Os nomes dos blocos de vídeo com o indicador de fala ligado. Sem ligar as legendas da pessoa. */
export function quemFala(raiz: Raiz): string[] {
  const nomes = new Set<string>();
  for (const bloco of Array.from(raiz.querySelectorAll("[data-participant-id]"))) {
    if (!bloco.querySelector(FALANDO)) continue;
    const comNome = bloco.querySelector("[data-self-name]");
    const n = limparNome(comNome ? comNome.getAttribute("data-self-name") : bloco.innerText);
    if (n) nomes.add(n);
  }
  return [...nomes];
}

/** Os trechos de quem falou. O tempo é o do áudio: quem chama passa o "agora" já sem as pausas. */
export class LinhaDoTempo {
  private abertos = new Map<string, { s: number; e: number }>();
  private feitos: Turno[];

  constructor(anteriores: Turno[] = []) {
    this.feitos = [...anteriores];
  }

  /** Uma leitura da tela: quem está falando agora. Quem sumiu há mais de 1 s fecha o trecho. */
  marcar(nomes: string[], agoraMs: number) {
    for (const n of nomes) {
      const o = this.abertos.get(n);
      if (o) o.e = agoraMs; else this.abertos.set(n, { s: agoraMs, e: agoraMs });
    }
    for (const [n, o] of this.abertos) {
      if (agoraMs - o.e > SILENCIO_FECHA_MS) this.fechar1(n, o);
    }
  }

  /** Pausa ou fim: fecha todos os trechos abertos. */
  fechar() {
    for (const [n, o] of this.abertos) this.fechar1(n, o);
  }

  /** Os trechos até aqui, com os abertos fechados no último momento visto, em ordem de início. */
  turnos(): Turno[] {
    const abertos = [...this.abertos].map(([n, o]) => turno(n, o));
    return [...this.feitos, ...abertos].sort((a, b) => a.startMs - b.startMs).slice(-MAX_TRECHOS);
  }

  private fechar1(n: string, o: { s: number; e: number }) {
    this.feitos.push(turno(n, o));
    this.abertos.delete(n);
    if (this.feitos.length > MAX_TRECHOS) this.feitos.splice(0, this.feitos.length - MAX_TRECHOS);
  }
}

const turno = (name: string, o: { s: number; e: number }): Turno =>
  ({ name, startMs: Math.max(0, Math.round(o.s)), endMs: Math.max(0, Math.round(Math.max(o.e, o.s + TRECHO_MINIMO_MS))) });
