/** Id público que a API usa nas rotas (#161): UUID completo. Número, id curto ou outro texto não chega a ir para a API. */
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function ehIdPublico(id: string): boolean {
  return UUID.test(id.trim());
}
