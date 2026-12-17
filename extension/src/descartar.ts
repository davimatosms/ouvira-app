// Descartar a gravação sem enviar (#357), o mesmo caminho que o robô ganhou na #349:
// se alguém pede para não gravar, quem grava desiste e nada desta reunião fica na conta.
import type { RecState } from "./types";

/** Só gravando ou pausada. Durante o envio o áudio já está saindo. */
export const podeDescartar = (rec?: RecState) => rec?.status === "recording" || rec?.status === "paused";

export const PERGUNTA_DESCARTAR = "Apagar esta gravação? Nada desta reunião vai ser guardado.";

/** O que o offscreen conseguiu fazer. `aoVivo`: havia trechos no servidor; `apagouAoVivo`: o DELETE confirmou. */
export interface ResultadoDescarte { ok: boolean; aoVivo: boolean; apagouAoVivo: boolean }

/** "falha": nada foi apagado e a gravação segue; aparece na tela Gravando. Os outros aparecem na tela Pronto. */
export interface AvisoDescarte { texto: string; tipo: "ok" | "aviso" | "falha" }

/** Texto mostrado depois do descarte. Só diz que apagou o que estava no servidor se o servidor confirmou. */
export function avisoDoDescarte(r: ResultadoDescarte | undefined): AvisoDescarte {
  if (!r?.ok) return { texto: "Não conseguimos descartar a gravação. Tente de novo.", tipo: "falha" };
  if (!r.aoVivo) return { texto: "Gravação apagada. Nada desta reunião foi enviado.", tipo: "ok" };
  if (r.apagouAoVivo) return { texto: "Gravação apagada, inclusive o que já tinha ido ao vivo.", tipo: "ok" };
  return {
    texto: "Apagamos a gravação daqui, mas não conseguimos confirmar que o que já tinha ido ao vivo foi apagado. Abra a reunião no app e apague por lá.",
    tipo: "aviso",
  };
}

/**
 * O aviso continua na tela? O de falha só enquanto a gravação segue (ela não foi apagada).
 * Os de sucesso ficam até a pessoa começar outra gravação, mesmo que um estado antigo da gravação
 * chegue do storage depois da resposta do descarte (o Chrome não garante essa ordem).
 */
export function avisoContinua(aviso: AvisoDescarte | null, rec?: RecState): boolean {
  if (!aviso) return false;
  return aviso.tipo === "falha" ? podeDescartar(rec) : true;
}

/** Ao abrir a confirmação, o foco vai para "Cancelar"; num render no meio, fica onde a pessoa deixou. */
export const focoDoDescarte = (anterior: string | null) => (anterior === "descartar-apagar" ? "descartar-apagar" : "descartar-cancelar");
