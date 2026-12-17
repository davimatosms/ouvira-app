// #403: a tela de entrar promete que a gravação guardada "vai depois que você entrar".
// Ao entrar, só a gravação que parou por sessão expirada é reenviada sozinha; outros erros esperam o botão.
import type { RecState } from "./types";

export function reenviarAoEntrar(rec: RecState | undefined, msgSessaoExpirada: string): boolean {
  return rec?.status === "error" && !!rec.retryable && rec.error === msgSessaoExpirada;
}
