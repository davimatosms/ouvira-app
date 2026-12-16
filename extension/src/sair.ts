// Sair da conta pelo avatar do popup (#268): um clique só abre a confirmação, e não dá para sair gravando.
import type { RecState } from "./types";

/** Gravando, pausado ou enviando: sair agora atrapalharia o envio. */
export const saidaBloqueada = (rec?: RecState) =>
  rec?.status === "recording" || rec?.status === "paused" || rec?.status === "uploading";

export const TITULO_SAIR_BLOQUEADO = "Dá para sair da conta depois de parar a gravação";

/** Atributos do botão do avatar: título, rótulo e se fica desabilitado. */
export function avatarSair(email: string, rec?: RecState) {
  if (saidaBloqueada(rec)) return { title: TITULO_SAIR_BLOQUEADO, label: TITULO_SAIR_BLOQUEADO, disabled: true };
  return { title: `${email} · sair da conta`, label: "Sair da conta", disabled: false };
}

export const perguntaSair = (email: string) => `Sair da conta ${email}?`;

/** Botão que recebe o foco depois de um render: "Cancelar" ao abrir, ou "Sair" se a pessoa já estava nele. */
export const botaoComFoco = (anterior: string | null) => (anterior === "sair-confirmar" ? "sair-confirmar" : "sair-cancelar");

/** A confirmação só aparece se foi aberta e se sair ainda é permitido (a gravação pode ter começado depois). */
export const mostrarConfirmacao = (aberta: boolean, rec?: RecState) => aberta && !saidaBloqueada(rec);
