// Últimas reuniões no popup (#196): título, data e status de cada uma, com link para o app web.

/** O que a extensão usa de cada item de GET /api/meetings. */
export interface ReuniaoResumo { id: string; title: string; createdAt: string; status: string }

export interface ItemRecente { titulo: string; quando: string; status: string; tom: "ok" | "erro" | "andamento"; href: string }

export const QUANTAS_RECENTES = 3;

const STATUS: Record<string, { texto: string; tom: ItemRecente["tom"] }> = {
  QUEUED: { texto: "Na fila", tom: "andamento" },
  LIVE: { texto: "Ao vivo", tom: "andamento" },
  PROCESSING: { texto: "Processando", tom: "andamento" },
  DONE: { texto: "Pronta", tom: "ok" },
  FAILED: { texto: "Erro", tom: "erro" },
};

/** "Hoje, 14:30", "Ontem, 09:05" ou "12/12, 16:00", no fuso do navegador. */
export function quando(iso: string, agora = new Date()): string {
  const d = new Date(iso);
  if (isNaN(d.getTime())) return "";
  const hora = d.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
  const dia = (x: Date) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
  const dias = Math.round((dia(agora) - dia(d)) / 86_400_000);
  if (dias === 0) return `Hoje, ${hora}`;
  if (dias === 1) return `Ontem, ${hora}`;
  return `${d.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}, ${hora}`;
}

/** As 3 mais novas, prontas para mostrar. A API já manda as mais novas primeiro. */
export function montarRecentes(lista: ReuniaoResumo[], appUrl: string, agora = new Date()): ItemRecente[] {
  const base = appUrl.replace(/\/+$/, "");
  return lista.slice(0, QUANTAS_RECENTES).map((r) => {
    const s = STATUS[r.status] ?? STATUS.PROCESSING;
    return {
      titulo: r.title?.trim() || "Reunião sem título",
      quando: quando(r.createdAt, agora),
      status: s.texto,
      tom: s.tom,
      href: `${base}/app/reuniao/?id=${encodeURIComponent(r.id)}`,
    };
  });
}

export type TelaRecentes = "pronto" | "consent" | "outra";

export interface EstadoAvisado {
  tela: TelaRecentes;
  avisei: boolean;
  bloco: string;
}

export interface PedidoChegada {
  marcaAntes: string | null;
  marcaAgora: string | null;
  sessaoExpirada: boolean;
  html: string;
}

export interface EfeitoChegada {
  estado: EstadoAvisado;
  repintar: boolean;
  atualizarBloco: boolean;
}

/**
 * A lista chegou. Só preenche o bloco da tela de gravar, e só se a conta
 * for a mesma de quando a chamada saiu. Nunca pede para recriar a tela.
 */
export function aplicarChegadaDaLista(estado: EstadoAvisado, p: PedidoChegada): EfeitoChegada {
  const mesmaConta = p.marcaAntes !== null && p.marcaAntes === p.marcaAgora && !p.sessaoExpirada;
  if (!mesmaConta || estado.tela !== "pronto") {
    return { estado, repintar: false, atualizarBloco: false };
  }
  return { estado: { ...estado, bloco: p.html }, repintar: false, atualizarBloco: true };
}

export function gravarLiberado(estado: EstadoAvisado): boolean {
  return estado.tela === "consent" && estado.avisei;
}

export function podeEscreverPronto(tela: TelaRecentes, logado: boolean): boolean {
  return logado && tela === "pronto";
}

const ESC: Record<string, string> = { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" };
export const escHtml = (s: string) => s.replace(/[&<>"']/g, (c) => ESC[c]!);

export function htmlBlocoRecentes(itens: ItemRecente[]): string {
  if (!itens.length) return "";
  const lis = itens.map((r) =>
    `<li><a href="${escHtml(r.href)}" target="_blank" rel="noopener"><span class="t">${escHtml(r.titulo)}</span><span class="q">${escHtml(r.quando)}</span><span class="s ${r.tom}">${escHtml(r.status)}</span></a></li>`).join("");
  return `<div class="recentes"><div class="sec" style="font-weight:600;font-size:13px">Últimas reuniões</div><ul>${lis}</ul></div>`;
}

/** Exemplos do modo demo. */
export function recentesDemo(agora = new Date()): ReuniaoResumo[] {
  const h = (horas: number) => new Date(agora.getTime() - horas * 3_600_000).toISOString();
  return [
    { id: "demo-1", title: "Daily do time", createdAt: h(0.5), status: "PROCESSING" },
    { id: "demo-2", title: "1:1 com a Ana", createdAt: h(26), status: "DONE" },
    { id: "demo-3", title: "Cliente · proposta", createdAt: h(74), status: "DONE" },
  ];
}
