// #373: o service worker conversa com o documento offscreen por mensagem. Se a mensagem falhar (o documento
// acabou de abrir e ainda não ouve, ou o Chrome o fechou), o estado não pode ficar "gravando" ou "enviando"
// para sempre: a gravação vai para erro, o popup deixa fechar e uma nova gravação pode começar.
import { elapsedMs, type RecState } from "./types";

export const MSG_CAPTURA_PERDIDA =
  "A gravação se perdeu: o Chrome fechou a captura do áudio antes do envio. Dá para gravar de novo.";

/** A resposta do offscreen veio e disse ok? Uma mensagem que falhou ou ficou sem resposta conta como não. */
export const respondeuOk = (p: Promise<{ ok?: boolean } | undefined>) =>
  p.then((r) => r?.ok === true, () => false);

/** Estado de erro, sem "Tentar de novo" (não há áudio guardado), com o tempo gravado congelado. */
export function capturaPerdida(rec: RecState, agora = Date.now()): RecState {
  return {
    ...rec, status: "error", error: MSG_CAPTURA_PERDIDA, retryable: false, accumulatedMs: elapsedMs(rec, agora),
    progress: 0, adiadoAte: undefined, downloadUrl: undefined, semSom: false,
  };
}

/**
 * #415: o "Tentar de novo" não começou. Sem resposta do offscreen (o Chrome o fechou ou ele não ouviu), volta
 * ao erro de antes, com o arquivo para baixar e o "Tentar de novo". Se ele respondeu que não tem mais o áudio,
 * não há o que reenviar: vira a captura perdida e o popup deixa fechar.
 */
export function reenvioNaoComecou(antes: RecState, resposta: { ok?: boolean } | undefined, agora = Date.now()): RecState {
  return resposta ? capturaPerdida(antes, agora) : antes;
}

/**
 * #426: pausar ou retomar sem o ok do offscreen. Se o documento não existe mais, a gravação já se perdeu e a
 * pessoa precisa saber agora, não só quando parar. Se ele ainda existe, nada muda (undefined).
 */
export function aposPausaRecusada(rec: RecState, offscreenExiste: boolean, agora = Date.now()): RecState | undefined {
  return offscreenExiste ? undefined : capturaPerdida(rec, agora);
}
