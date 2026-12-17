// Texto e botões da pílula para cada estado da gravação (#212). Só o content.ts importa
// este módulo, para o Vite embuti-lo no content.js (arquivo único).

export interface EstadoPilula {
  pausado: boolean;
  texto: string;
  /** Mensagem que o botão de pausar/retomar manda ao background (a mesma do popup). */
  acao: "pause" | "resume";
  rotulo: "Pausar" | "Retomar";
}

export function estadoDaPilula(status: string): EstadoPilula {
  const pausado = status === "paused";
  return pausado
    ? { pausado, texto: "Pausado", acao: "resume", rotulo: "Retomar" }
    : { pausado, texto: "Ouvira gravando", acao: "pause", rotulo: "Pausar" };
}

/**
 * #367: o que anunciar ao leitor de tela quando o estado muda. Só a troca é anunciada
 * (o tempo nunca fica em região viva). Mesmo texto de antes: nada.
 */
export const anuncioDoEstado = (anterior: string | null, texto: string): string | null =>
  anterior === texto ? null : texto;
