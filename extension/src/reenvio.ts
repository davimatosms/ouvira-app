// #379: contador do "Reenviar código" na tela do código por e-mail.

export const ESPERA_REENVIO_MS = 60_000;

/** Segundos que faltam para poder reenviar (0 quando já pode). */
export const segundosParaReenviar = (reenviarEm: number, agora = Date.now()) =>
  Math.max(0, Math.ceil((reenviarEm - agora) / 1000));

/** "Reenviar em 1:00", "Reenviar em 0:09"... */
export function textoReenvio(segundos: number): string {
  const s = Math.max(0, Math.floor(segundos));
  return `Reenviar em ${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
}

/**
 * O que o relógio de 1 s faz na tela do código: atualiza o texto enquanto falta tempo e, quando o tempo
 * acaba, mostra o botão uma vez. Sem limite de quanto tempo depois: um tique atrasado não deixa o texto
 * preso em "0:01" (#380).
 */
export function acaoDoTique(segundos: number, temBotao: boolean): "texto" | "botao" | "nada" {
  if (segundos > 0) return "texto";
  return temBotao ? "nada" : "botao";
}

/** Conteúdo de `#reenviar`: o texto do contador ou o botão (#381: só este trecho muda, a tela não é redesenhada). */
export function htmlDoReenvio(segundos: number, esc: (t: string) => string): string {
  return segundos > 0
    ? esc(textoReenvio(segundos))
    : `<button type="button" class="link" id="reenvia">Reenviar código</button>`;
}
