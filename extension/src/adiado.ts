// #185: envio da gravação barrado pelo limite de ritmo da API (429 com Retry-After, PR #176).
// A gravação fica guardada e o envio é tentado de novo depois da espera, no máximo 3 vezes; depois disso
// a pessoa baixa o arquivo ou tenta de novo pelo botão. Nada de tentar em loop.
// Sem chrome.*: roda no documento offscreen e nos testes.

import { ApiError, LimiteDeEnvio } from "./api";

export const MAX_REENVIOS_429 = 3;

export const MSG_ADIADO_ESGOTADO =
  "A Ouvira recebeu muitos envios seus em pouco tempo e o envio não entrou depois de 3 tentativas. Baixe o arquivo para não perder a gravação, ou tente de novo daqui a pouco.";

export interface EsperaDeps {
  sleep?: (ms: number) => Promise<void>;
  now?: () => number;
  /** Avisa que o envio foi adiado: até quando (ms) e qual reenvio vem (1 a 3). */
  onAdiado?: (ateMs: number, reenvio: number) => void;
}

/** Chama enviar(); a cada 429 espera o Retry-After e tenta de novo, até MAX_REENVIOS_429 vezes. */
export async function enviarComEspera<T>(enviar: () => Promise<T>, deps: EsperaDeps = {}): Promise<T> {
  const sleep = deps.sleep ?? ((ms: number) => new Promise<void>((r) => setTimeout(r, ms)));
  const now = deps.now ?? Date.now;
  for (let reenvio = 0; ; reenvio++) {
    try {
      return await enviar();
    } catch (e) {
      if (!(e instanceof LimiteDeEnvio)) throw e;
      if (reenvio >= MAX_REENVIOS_429) throw new ApiError(MSG_ADIADO_ESGOTADO);
      const ms = e.esperaS * 1000;
      deps.onAdiado?.(now() + ms, reenvio + 1);
      await sleep(ms);
    }
  }
}
