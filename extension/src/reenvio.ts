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
