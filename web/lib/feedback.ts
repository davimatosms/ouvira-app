/** Feedback por tela: a pergunta que cada tela faz e quando ela pode abrir sozinha. */

type Tela = { context: string; nome: string; pergunta: string };

const tela = (context: string, nome: string, de: string): Tela => ({ context, nome, pergunta: `O que você está achando ${de}?` });

/**
 * Rota -> pergunta. `context` é a chave guardada no banco e não muda: são os mesmos valores que o app já mandava.
 * Nunca leva o id da reunião, a busca nem outra parte do endereço.
 */
const TELAS: Tela[] = [
  tela("/app/reuniao/", "Reunião", "desta reunião"),
  tela("/app/agenda/", "Agenda", "da Agenda"),
  tela("/app/tarefas/", "Tarefas", "das Tarefas"),
  tela("/app/perguntar/", "Perguntar", "do Perguntar"),
  tela("/app/planos/", "Planos", "dos Planos"),
  tela("/app/conta/", "Conta", "da sua conta"),
  tela("/app/integracoes/", "Integrações", "das Integrações"),
  tela("/app/", "Lista de reuniões", "da lista de reuniões"),
];
const OUTRA = tela("app", "Outra tela", "do Ouvira");

export function telaDoFeedback(pathname: string): Tela {
  const rota = pathname.endsWith("/") ? pathname : `${pathname}/`;
  return TELAS.find((t) => t.context === rota) ?? OUTRA;
}

/** Nome da tela para o painel do admin, a partir do `context` guardado. */
export function nomeDaTela(context: string | null): string {
  if (!context) return "Sem tela";
  if (context.startsWith("extensao")) return context.replace("extensao", "Extensão");
  return [...TELAS, OUTRA].find((t) => t.context === context)?.nome ?? context;
}

export const NOTAS = ["Ruim", "Fraco", "Ok", "Bom", "Ótimo"];

/** Tempo para ver o resultado da reunião antes de a pergunta abrir sozinha. */
export const ESPERA_PERGUNTA_MS = 15_000;

/** A pergunta só abre sozinha com a pessoa parada na tela: nada tocando, sem digitar, sem modal e com a aba à vista. */
export function podeAbrirSozinha(s: { esperouMs: number; tocando: boolean; digitando: boolean; modalAberto: boolean; abaVisivel: boolean }): boolean {
  return s.esperouMs >= ESPERA_PERGUNTA_MS && s.abaVisivel && !s.tocando && !s.digitando && !s.modalAberto;
}

/**
 * Pergunta ao servidor se pode abrir. Ele diz sim uma vez por pessoa e grava a marca antes de responder,
 * então qualquer falha aqui vira "não abre": nunca repete.
 */
export async function reservarPergunta(gravando: () => Promise<boolean>, reservar: () => Promise<boolean>): Promise<boolean> {
  try {
    if (await gravando()) return false;
    return (await reservar()) === true;
  } catch {
    return false;
  }
}
