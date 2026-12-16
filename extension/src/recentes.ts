// Últimas reuniões no popup (#196): título, data e status de cada uma, com link para o app web.

/** O que a extensão usa de cada item de GET /api/meetings. */
export interface ReuniaoResumo { id: string; title: string; createdAt: string; status: string }

export interface ItemRecente { titulo: string; quando: string; status: string; tom: "ok" | "erro" | "andamento"; href: string }

export const QUANTAS_RECENTES = 3;

const STATUS: Record<string, { texto: string; tom: ItemRecente["tom"] }> = {
  QUEUED: { texto: "Na fila", tom: "andamento" },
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

/** O popup de hoje chama render() quando a lista volta: a tela inteira é recriada. */
export function aplicarChegadaDaLista(estado: EstadoAvisado, p: PedidoChegada): EfeitoChegada {
  if (p.marcaAntes !== null) {
    return {
      estado: { tela: p.sessaoExpirada ? "pronto" : estado.tela, avisei: false, bloco: p.html },
      repintar: true,
      atualizarBloco: false,
    };
  }
  return { estado, repintar: false, atualizarBloco: false };
}

export function gravarLiberado(estado: EstadoAvisado): boolean {
  return estado.tela === "consent" && estado.avisei;
}

/** telaPronto grava o HTML depois do await sem olhar a tela atual. */
export function podeEscreverPronto(_tela: TelaRecentes, _logado: boolean): boolean {
  return true;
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
