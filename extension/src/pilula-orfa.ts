// Pílula órfã (#368). Quando a extensão é atualizada ou recarregada, o content script antigo fica
// na aba, mas perde a ligação com a extensão: chrome.runtime.id some e as mensagens falham.
// A gravação já parou (o offscreen foi fechado), então a pílula sai da tela.
// Só o content.ts importa este módulo (o content script precisa sair como um arquivo único).

/** A ligação com a extensão ainda existe? Sem `runtime` ou sem `id`: perdida. */
export const ligacaoViva = (runtime: { id?: string } | undefined): boolean => {
  try {
    return !!runtime?.id;
  } catch {
    return false; // alguns navegadores lançam erro ao ler o id de um contexto invalidado
  }
};
