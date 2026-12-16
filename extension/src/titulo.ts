// Título da reunião (#213): sugerido a partir do título da aba, editável no popup antes de gravar.

export const TITULO_MAX = 120;

/** Título de sempre quando a página não diz o nome: "Tipo · dd/mm/aaaa". */
export function tituloPadrao(tipo: string, data: Date): string {
  return `${tipo} · ${data.toLocaleDateString("pt-BR")}`;
}

// Nomes que as plataformas põem na aba quando ainda não há nome de reunião.
const GENERICOS = new Set([
  "", "meet", "google meet", "microsoft teams", "teams", "zoom", "zoom meeting", "reunião zoom", "reunião do zoom",
  "chat", "calendar", "calendário", "calendario", "meeting", "reunião", "reuniao", "activity", "atividade",
  "nova reunião", "new meeting", "meeting now", "reunir agora", "join", "entrar",
]);
const CODIGO_MEET = /^[a-z]{3,4}-[a-z]{4}-[a-z]{3,4}$/i;

/** Tira do título da aba o nome da plataforma e contadores; `null` quando não sobra um nome de reunião. */
export function limparTituloDaAba(tituloDaAba: string | undefined | null): string | null {
  let t = (tituloDaAba ?? "").replace(/\s+/g, " ").trim();
  t = t.replace(/^\(\d+\+?\)\s*/, ""); // "(3) Chat | Microsoft Teams"
  t = t.replace(/^(google )?meet\s*[-–—:|]\s*/i, "");
  t = t.replace(/\s*[-–—|]\s*(google meet|meet|microsoft teams|teams|zoom( workplace)?)$/i, "");
  t = t.replace(/^(microsoft teams|zoom( workplace)?)\s*[-–—|:]\s*/i, "");
  t = t.trim();
  if (GENERICOS.has(t.toLowerCase()) || CODIGO_MEET.test(t) || /^\d[\d\s-]{6,}$/.test(t)) return null;
  return t.slice(0, TITULO_MAX).trim();
}

/** Título que aparece no campo: o nome da reunião na página ou, sem ele, o padrão. */
export function tituloSugerido(tituloDaAba: string | undefined | null, padrao: string): string {
  return limparTituloDaAba(tituloDaAba) ?? padrao;
}

/** O que vai no `start`: sem espaços sobrando, até 120 caracteres; vazio volta ao padrão. */
export function normalizarTitulo(digitado: string, padrao: string): string {
  const t = digitado.replace(/\s+/g, " ").trim().slice(0, TITULO_MAX).trim();
  return t || padrao;
}
