/**
 * Atalhos de teclado da busca do app (issue #219). Funções puras, sem DOM, para dar para testar no Node.
 * "/" foca a busca só fora de campos de texto (senão a barra é digitada normalmente). Ctrl+K e Cmd+K focam
 * de qualquer lugar. Nada acontece com uma janela (modal) aberta, para não tirar o foco de dentro dela.
 */
export type Tecla = { key: string; ctrlKey: boolean; metaKey: boolean; altKey: boolean; shiftKey: boolean };

export function atalhoDeBusca(t: Tecla, emCampoDeTexto: boolean, janelaAberta: boolean): boolean {
  if (janelaAberta || t.altKey) return false;
  if ((t.ctrlKey || t.metaKey) && !t.shiftKey && t.key.toLowerCase() === "k") return true;
  return t.key === "/" && !t.ctrlKey && !t.metaKey && !emCampoDeTexto;
}

/** "⌘K" no Mac, iPhone e iPad; "Ctrl K" no resto. */
export function rotuloAtalho(plataforma: string): string {
  return /mac|iphone|ipad|ipod/i.test(plataforma) ? "⌘K" : "Ctrl K";
}
