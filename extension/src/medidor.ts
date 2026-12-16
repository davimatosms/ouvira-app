// Medidor de volume na pílula (#253): o offscreen manda o nível do áudio misturado no máximo 4 vezes por segundo.
// Só o offscreen.ts importa este módulo. O nível é só um número; nada do áudio sai daqui.

/** Intervalo mínimo entre dois envios de nível (250 ms = 4 por segundo). */
export const ENVIAR_NIVEL_A_CADA_MS = 250;

/** Segura os envios para não passar de 4 por segundo, mesmo se o medidor rodar mais rápido. */
export class LimitadorNivel {
  private ultimo = Number.NEGATIVE_INFINITY;
  constructor(private readonly intervaloMs = ENVIAR_NIVEL_A_CADA_MS) {}

  /** true quando já pode mandar outro nível; marca o envio. */
  pode(agoraMs: number): boolean {
    if (agoraMs - this.ultimo < this.intervaloMs) return false;
    this.ultimo = agoraMs;
    return true;
  }

  reiniciar() { this.ultimo = Number.NEGATIVE_INFINITY; }
}
