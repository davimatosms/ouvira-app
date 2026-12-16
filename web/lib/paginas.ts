/**
 * Paginação da lista de reuniões (GET /api/meetings com `before` e o cabeçalho X-Next-Cursor).
 * Sem imports, para os testes em scripts/ rodarem direto no Node.
 */

/** Uma página da API: os itens e o cursor da próxima (null quando acabou). */
export type Pagina<T> = { items: T[]; next: string | null };

type Item = { id: string; createdAt: string };

/**
 * Junta a primeira página (recarregada de tempos em tempos) com o que já foi carregado antes.
 * Das antigas ficam só as que não estão na primeira página e não são mais novas que o fim dela:
 * as mais novas que sumiram da primeira página foram apagadas ou mudaram de filtro.
 * Assim uma reunião nova não abre buraco entre as páginas nem repete itens.
 */
export function juntarPaginas<T extends Item>(primeira: T[], antigas: T[]): T[] {
  if (antigas.length === 0) return primeira;
  const ids = new Set(primeira.map((x) => x.id));
  const ultima = primeira[primeira.length - 1];
  const limite = ultima ? new Date(ultima.createdAt).getTime() : -Infinity;
  const resto = antigas.filter((x) => !ids.has(x.id) && new Date(x.createdAt).getTime() <= limite);
  return primeira.concat(resto);
}

/** Lê o cabeçalho X-Next-Cursor: vazio ou ausente quer dizer que não há mais páginas. */
export function cursorDe(valor: string | null | undefined): string | null {
  const v = valor?.trim();
  return v ? v : null;
}
