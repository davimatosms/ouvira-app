// #428: o pedido do código roda no service worker, e a janela do captcha fecha o popup. O popup que abre
// depois lê loginPendente para saber em que pé o pedido está, e acompanha as mudanças até o código chegar.
import { LOGIN_PENDENTE_MS, type LoginPendente } from "./types";

/** Depois disso, um pedido sem resposta (o service worker dormiu no meio) deixa de segurar o botão. */
export const PEDIDO_MS = 2 * 60_000;

export type FaseDoLogin = "nada" | "pedindo" | "codigo" | "falhou";

export function faseDoLogin(lp: LoginPendente | undefined, agora = Date.now()): FaseDoLogin {
  if (!lp) return "nada";
  if (lp.erro) return "falhou";
  if (!lp.sentAt) return lp.pedidoEm && agora - lp.pedidoEm < PEDIDO_MS ? "pedindo" : "nada";
  return agora - lp.sentAt < LOGIN_PENDENTE_MS ? "codigo" : "nada";
}
