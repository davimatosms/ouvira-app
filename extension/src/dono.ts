// #432: a gravação é de quem estava logado ao começar. Reenviar com outra conta mandaria o áudio para o perfil errado.
import type { Auth, RecState } from "./types";

/** E-mail da conta dona da gravação quando a conta logada agora é outra; senão, undefined. */
export function outraConta(rec: Pick<RecState, "conta"> | undefined, auth: Pick<Auth, "user"> | null | undefined): string | undefined {
  const dona = rec?.conta?.trim();
  const agora = auth?.user?.email?.trim();
  if (!dona || !agora) return undefined; // gravação antiga sem dona, ou ninguém logado: segue como antes
  return dona.toLowerCase() === agora.toLowerCase() ? undefined : dona;
}

export const msgOutraConta = (email: string) => `Esta gravação é da conta ${email}. Entre nessa conta para enviar.`;
