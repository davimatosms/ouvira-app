// Aviso de gravação sem som (#195): se a mistura (aba + microfone) passar 60 s seguidos em silêncio,
// a pílula e o popup avisam. Nada do áudio é guardado aqui: só o nível de cada segundo.

/** Abaixo disso (RMS de 0 a 1, ≈ -46 dBFS) é silêncio: chiado e ruído de fundo baixo não contam como som. */
export const LIMIAR_SOM = 0.005;
/** Tempo de silêncio seguido até o aviso aparecer. */
export const SILENCIO_MS = 60_000;
/** De quanto em quanto tempo o offscreen mede o nível. */
export const MEDIR_A_CADA_MS = 1_000;

/** Nível RMS de um trecho de amostras (-1..1). */
export function nivelRms(amostras: Float32Array): number {
  if (!amostras.length) return 0;
  let soma = 0;
  for (const x of amostras) soma += x * x;
  return Math.sqrt(soma / amostras.length);
}

/** Decide se a gravação está sem som. `medir` devolve true quando o aviso deve aparecer. */
export class DetectorSilencio {
  private silencioDesde: number | null = null;
  constructor(private readonly limiteMs = SILENCIO_MS, private readonly limiar = LIMIAR_SOM) {}

  medir(rms: number, agoraMs: number): boolean {
    if (rms >= this.limiar) { this.silencioDesde = null; return false; }
    this.silencioDesde ??= agoraMs;
    return agoraMs - this.silencioDesde >= this.limiteMs;
  }

  /** Pausa: o tempo pausado não conta como silêncio. */
  reiniciar() { this.silencioDesde = null; }
}
