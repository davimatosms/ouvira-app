// Pílula recolhida (#310). Só o content.ts importa este módulo: assim o Vite o embute
// no content.js, que precisa ser um arquivo único.

export const CHAVE_RECOLHIDA = "pilulaRecolhida";
/** Clique que expandiu a pílula: um duplo clique logo depois não deve voltar ao canto. */
export const JANELA_DUPLO_CLIQUE_MS = 500;

/** Recolhida ou não, por plataforma (como a posição do #211). Formato estranho vira "expandida". */
export function lerRecolhida(salvas: unknown, plataforma: string): boolean {
  if (!salvas || typeof salvas !== "object") return false;
  return (salvas as Record<string, unknown>)[plataforma] === true;
}

/** Devolve o objeto novo, sem mexer no recebido. Só guarda as plataformas recolhidas. */
export function gravarRecolhida(salvas: unknown, plataforma: string, recolhida: boolean): Record<string, true> {
  const base: Record<string, true> = {};
  if (salvas && typeof salvas === "object") {
    for (const [k, v] of Object.entries(salvas as Record<string, unknown>)) if (v === true) base[k] = true;
  }
  if (recolhida) base[plataforma] = true;
  else delete base[plataforma];
  return base;
}

/** Texto do botão (e do título da pílula recolhida): diz o que o clique faz. */
export const rotuloRecolher = (recolhida: boolean) => (recolhida ? "Expandir" : "Recolher");

/**
 * Soltar o ponteiro na pílula expande só quando ela está recolhida, o aperto não virou
 * arraste e não foi num botão.
 */
export function cliqueExpande(recolhida: boolean, arrastou: boolean, emBotao: boolean): boolean {
  return recolhida && !arrastou && !emBotao;
}

export interface AtributosPilula { role: "button" | "group"; label: string; tabIndex: number | null; title: string }

/**
 * #367: aberta, a pílula é um grupo com nome (não uma região viva: o tempo mudaria a cada segundo
 * no leitor de tela). Recolhida, é o botão de expandir.
 */
export function atributosDaPilula(recolhida: boolean): AtributosPilula {
  return recolhida
    ? { role: "button", label: `${rotuloRecolher(true)} a pílula da gravação`, tabIndex: 0, title: "Clique para expandir. Arraste para mudar de lugar." }
    : { role: "group", label: "Gravação da Ouvira", tabIndex: null, title: "Arraste para mudar de lugar. Duplo clique volta ao canto." };
}
