/**
 * Campo "E-mails dos participantes" do "Enviar robô agora" (#317).
 * Aceita e-mails separados por vírgula, ponto e vírgula, espaço ou linha, e também o formato
 * "Nome <email>" colado de um convite. Tira repetidos e põe em minúsculas.
 */
export const MAX_EMAILS_PARTICIPANTES = 50;

// Mesma ideia do @Email da API: algo@dominio.tld, sem espaço.
const EMAIL = /^[^\s@<>(),;:"]+@[^\s@<>(),;:"]+\.[^\s@<>(),;:".]{2,}$/;

export type EmailsLidos = { emails: string[]; invalidos: string[] };

export function lerEmails(texto: string): EmailsLidos {
  const emails: string[] = [];
  const invalidos: string[] = [];
  // "Ana Souza <ana@cliente.com>" vira só o e-mail entre < >; o nome antes some.
  const limpo = texto.replace(/[^,;\n<>]*<([^<>]*)>/g, " $1 ");
  for (const parte of limpo.split(/[\s,;]+/)) {
    const t = parte.trim().replace(/^mailto:/i, "");
    if (!t) continue;
    if (!EMAIL.test(t) || t.length > 254) {
      if (!invalidos.includes(t)) invalidos.push(t);
      continue;
    }
    const e = t.toLowerCase();
    if (!emails.includes(e)) emails.push(e);
  }
  return { emails, invalidos };
}

/** Mensagem de erro do campo, ou null quando a lista pode ir para a API. */
export function erroEmails(lidos: EmailsLidos): string | null {
  if (lidos.invalidos.length === 1) return `Confira este e-mail: ${lidos.invalidos[0]}`;
  if (lidos.invalidos.length > 1) return `Confira estes e-mails: ${lidos.invalidos.slice(0, 3).join(", ")}${lidos.invalidos.length > 3 ? "…" : ""}`;
  if (lidos.emails.length > MAX_EMAILS_PARTICIPANTES) return `Informe até ${MAX_EMAILS_PARTICIPANTES} e-mails de participantes.`;
  return null;
}
