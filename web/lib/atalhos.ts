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

/** "?" abre a lista de atalhos, só fora de campos de texto e sem outra janela aberta. O Shift é aceito: "?" é Shift+/ na maioria dos teclados. */
export function atalhoDeAjuda(t: Tecla, emCampoDeTexto: boolean, janelaAberta: boolean): boolean {
  if (janelaAberta || emCampoDeTexto || t.ctrlKey || t.metaKey || t.altKey) return false;
  return t.key === "?";
}

export type Atalho = { teclas: string[][]; descricao: string };
export type GrupoDeAtalhos = { titulo: string; nota?: string; itens: Atalho[] };

/** Os atalhos que existem hoje no app, para a janela "Atalhos do teclado". Cada item de teclas é uma combinação; várias são alternativas. */
export function listaDeAtalhos(plataforma: string): GrupoDeAtalhos[] {
  const mod = /mac|iphone|ipad|ipod/i.test(plataforma) ? "⌘" : "Ctrl";
  return [
    {
      titulo: "Em qualquer tela",
      itens: [
        { teclas: [["/"]], descricao: "Buscar reuniões, falas e tarefas" },
        { teclas: [[mod, "K"]], descricao: "Buscar, mesmo com o cursor num campo" },
        { teclas: [["?"]], descricao: "Mostrar esta lista de atalhos" },
        { teclas: [["Esc"]], descricao: "Fechar a janela ou o menu aberto" },
      ],
    },
    {
      titulo: "Na reunião",
      nota: "Com a linha do tempo do áudio selecionada",
      itens: [
        { teclas: [["←"], ["→"]], descricao: "Ir para a fala anterior ou a próxima" },
        { teclas: [["Home"], ["End"]], descricao: "Ir para a primeira ou a última fala" },
      ],
    },
  ];
}
