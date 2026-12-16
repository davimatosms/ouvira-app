/**
 * Trecho da busca na lista de reuniões (#263). Sem imports, para os testes em scripts/ rodarem direto no Node.
 * A API manda `snippet` (trecho em volta da palavra quando ela bateu fora do título; null no título ou sem busca).
 */

export type Parte = { texto: string; destaque: boolean };

/** `snippet` da API: só texto com conteúdo vira trecho; null, vazio ou outro tipo não mostram nada. */
export function lerTrecho(snippet: unknown): string | undefined {
  if (typeof snippet !== "string") return undefined;
  const t = snippet.replace(/\s+/g, " ").trim();
  return t || undefined;
}

const escapar = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");

/**
 * Corta um texto longo em volta da primeira ocorrência do termo (40 antes, até `max` no total), com "…" nas pontas cortadas.
 * Texto curto ou sem ocorrência volta igual (sem ocorrência, só o começo).
 */
export function recortarTrecho(texto: string, termo: string, max = 160): string {
  if (texto.length <= max) return texto;
  const t = termo.trim();
  const i = t ? texto.search(new RegExp(escapar(t), "iu")) : -1;
  const inicio = i > 40 ? i - 40 : 0;
  const fim = Math.min(texto.length, inicio + max);
  return `${inicio > 0 ? "…" : ""}${texto.slice(inicio, fim).trim()}${fim < texto.length ? "…" : ""}`;
}

/** Divide o texto nas ocorrências do termo (sem diferenciar maiúsculas), para envolver cada uma em <mark>. */
export function partesDestacadas(texto: string, termo: string): Parte[] {
  const t = termo.trim();
  if (!t) return texto ? [{ texto, destaque: false }] : [];
  const re = new RegExp(escapar(t), "giu");
  const partes: Parte[] = [];
  let ultimo = 0;
  for (const m of texto.matchAll(re)) {
    const i = m.index ?? 0;
    if (i > ultimo) partes.push({ texto: texto.slice(ultimo, i), destaque: false });
    partes.push({ texto: m[0], destaque: true });
    ultimo = i + m[0].length;
  }
  if (ultimo < texto.length) partes.push({ texto: texto.slice(ultimo), destaque: false });
  return partes;
}
