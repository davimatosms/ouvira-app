/**
 * Estado da conexão do app (#254). Sem imports, para os testes em scripts/ rodarem direto no Node.
 *
 * O app fica "sem conexão" quando o navegador diz que caiu (evento offline) ou quando uma chamada
 * à API falha por rede. Volta ao normal quando o navegador volta (online) ou quando qualquer resposta
 * chega do servidor. Na volta, as telas recarregam uma vez.
 */

export type EventoConexao = "offline" | "online" | "falha-rede" | "sucesso";
export type EstadoConexao = { semConexao: boolean };

/** Próximo estado e se as telas devem recarregar (só na volta de "sem conexão"). */
export function proximoEstado(estado: EstadoConexao, evento: EventoConexao): { estado: EstadoConexao; recarregar: boolean } {
  const semConexao = evento === "offline" || evento === "falha-rede";
  return { estado: { semConexao }, recarregar: estado.semConexao && !semConexao };
}

/** Tempo entre novas tentativas enquanto a faixa aparece e o navegador acha que está online. */
export const TENTAR_DE_NOVO_MS = 15_000;
/** Disparado na janela quando a conexão volta: cada carregamento recarrega uma vez. */
export const EVENTO_RECONECTOU = "ouvira:reconectou";
/** Disparado a cada TENTAR_DE_NOVO_MS: só os carregamentos que falharam tentam de novo. */
export const EVENTO_TENTAR = "ouvira:tentar-de-novo";

type Ouvinte = (estado: EstadoConexao, recarregar: boolean) => void;

/** Guarda o estado e avisa quem assina. Uma instância por aba (criarConexao só existe para os testes). */
export function criarConexao() {
  let estado: EstadoConexao = { semConexao: false };
  const ouvintes = new Set<Ouvinte>();
  return {
    atual: () => estado,
    notificar(evento: EventoConexao) {
      const r = proximoEstado(estado, evento);
      const mudou = r.estado.semConexao !== estado.semConexao;
      estado = r.estado;
      if (mudou) ouvintes.forEach((f) => f(estado, r.recarregar));
    },
    assinar(f: Ouvinte) {
      ouvintes.add(f);
      return () => { ouvintes.delete(f); };
    },
  };
}

export const conexao = criarConexao();
