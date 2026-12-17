// O popup recria a tela a cada render (#366). Quem usa o teclado não pode perder o lugar:
// depois do render, o foco volta para o mesmo controle, se ele ainda existir na tela nova.

/**
 * Id do controle que recebe o foco de volta, ou null.
 * `antes`: id do elemento com foco antes do render (null se não tinha id ou estava fora do popup).
 * `existe`: o id ainda está na tela nova. `perdido`: o foco caiu no corpo da página (ninguém o pegou de novo).
 */
export function focoParaRestaurar(antes: string | null, existe: (id: string) => boolean, perdido: boolean): string | null {
  if (!antes || !perdido) return null;
  return existe(antes) ? antes : null;
}
