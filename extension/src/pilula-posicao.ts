// Posição da pílula arrastável (#211). Só o content.ts importa este módulo:
// assim o Vite o embute no content.js, que precisa ser um arquivo único.

export interface Ponto { x: number; y: number }
export interface Tamanho { w: number; h: number }

/** Distância mínima (px) para um aperto virar arraste; abaixo disso é clique. */
export const LIMIAR_ARRASTE = 4;
/** Folga mínima entre a pílula e a borda da janela. */
export const MARGEM = 8;
export const CHAVE_POSICOES = "pilulaPos";

/** Uma chave por plataforma: a posição boa no Meet não é a mesma do Teams. */
export function plataformaDaPagina(hostname: string): string {
  const h = hostname.toLowerCase();
  if (h === "meet.google.com") return "meet";
  if (h === "teams.microsoft.com" || h === "teams.live.com" || h.endsWith(".teams.microsoft.com")) return "teams";
  if (h === "teams.cloud.microsoft" || h.endsWith(".teams.cloud.microsoft")) return "teams"; // endereço novo (#396)
  if (h === "zoom.us" || h.endsWith(".zoom.us")) return "zoom";
  return h;
}

/** Mantém a pílula inteira dentro da janela, com a margem. */
export function limitar(p: Ponto, t: Tamanho, janela: Tamanho, margem = MARGEM): Ponto {
  const maxX = Math.max(margem, janela.w - t.w - margem);
  const maxY = Math.max(margem, janela.h - t.h - margem);
  return {
    x: Math.round(Math.min(Math.max(p.x, margem), maxX)),
    y: Math.round(Math.min(Math.max(p.y, margem), maxY)),
  };
}

/** Aceita só o formato que gravamos; qualquer outra coisa vira "sem posição". */
export function lerPosicao(salvas: unknown, plataforma: string): Ponto | null {
  if (!salvas || typeof salvas !== "object") return null;
  const p = (salvas as Record<string, unknown>)[plataforma];
  if (!p || typeof p !== "object") return null;
  const { x, y } = p as Record<string, unknown>;
  return typeof x === "number" && typeof y === "number" && Number.isFinite(x) && Number.isFinite(y) ? { x, y } : null;
}

/** Devolve o objeto novo de posições, sem mexer no recebido. `null` apaga a da plataforma. */
export function gravarPosicao(salvas: unknown, plataforma: string, p: Ponto | null): Record<string, Ponto> {
  const base: Record<string, Ponto> = {};
  if (salvas && typeof salvas === "object") {
    for (const [k, v] of Object.entries(salvas as Record<string, unknown>)) {
      const ok = lerPosicao({ [k]: v }, k);
      if (ok) base[k] = ok;
    }
  }
  if (p) base[plataforma] = { x: Math.round(p.x), y: Math.round(p.y) };
  else delete base[plataforma];
  return base;
}

/** Acompanha um aperto: só vira arraste depois de passar do limiar. */
export class Arraste {
  private inicio: Ponto;
  private origem: Ponto;
  arrastando = false;
  constructor(ponteiro: Ponto, posicaoDaPilula: Ponto) {
    this.inicio = ponteiro;
    this.origem = posicaoDaPilula;
  }
  /** Posição nova da pílula, ou `null` enquanto ainda é só um clique. */
  mover(ponteiro: Ponto): Ponto | null {
    const dx = ponteiro.x - this.inicio.x, dy = ponteiro.y - this.inicio.y;
    if (!this.arrastando && Math.hypot(dx, dy) < LIMIAR_ARRASTE) return null;
    this.arrastando = true;
    return { x: this.origem.x + dx, y: this.origem.y + dy };
  }
}
