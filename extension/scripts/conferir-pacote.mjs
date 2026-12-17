// Confere a configuração antes de empacotar para a Chrome Web Store (#337).
// Sem as URLs da API e do app, o build sai em modo demo (sem rede) ou com "Abrir no Ouvira"
// em localhost, e isso não pode chegar ao beta.

/** Variáveis que o pacote da loja precisa ter, com https. */
export const OBRIGATORIAS = ["VITE_OUVIRA_API_URL", "VITE_OUVIRA_APP_URL"];

const COMANDO = "VITE_OUVIRA_API_URL=https://api.ouvira.app VITE_OUVIRA_APP_URL=https://ouvira.app npm run pack";

/**
 * Devolve a lista de problemas (vazia = pode empacotar). `OUVIRA_PACK_DEMO=1` empacota o demo
 * de propósito, sem conferir nada.
 * @param {Record<string, string | undefined>} env
 * @returns {string[]}
 */
export function conferirPacote(env) {
  if (env.OUVIRA_PACK_DEMO === "1") return [];
  const erros = [];
  for (const nome of OBRIGATORIAS) {
    const valor = (env[nome] ?? "").trim();
    if (!valor) erros.push(`${nome} não está definida.`);
    else if (!/^https:\/\/[^/\s]+/i.test(valor)) erros.push(`${nome} precisa começar com https:// (está "${valor}").`);
    else if (/^https:\/\/(localhost|127\.0\.0\.1)([:/]|$)/i.test(valor)) erros.push(`${nome} aponta para a máquina local ("${valor}").`);
  }
  return erros;
}

/** Mensagem para o terminal quando há problemas. */
export function mensagemDeErro(erros) {
  return [
    "Pacote não gerado: sem a configuração de produção a extensão sai em modo demo.",
    ...erros.map((e) => `- ${e}`),
    `Use, por exemplo: ${COMANDO}`,
    "Para empacotar o demo de propósito: OUVIRA_PACK_DEMO=1 npm run pack",
  ].join("\n");
}
