/**
 * Ações em lote (issue #220): roda `acao` para cada id, no máximo `paralelo` de cada vez (para não
 * estourar o limite da API), e separa o que deu certo do que falhou. Nunca rejeita.
 */
export async function emLote(ids: string[], acao: (id: string) => Promise<unknown>, paralelo = 4): Promise<{ ok: string[]; falhas: string[] }> {
  const ok: string[] = [];
  const falhas: string[] = [];
  let i = 0;
  async function trabalhador() {
    while (i < ids.length) {
      const id = ids[i++];
      try {
        await acao(id);
        ok.push(id);
      } catch {
        falhas.push(id);
      }
    }
  }
  await Promise.all(Array.from({ length: Math.max(1, Math.min(paralelo, ids.length)) }, trabalhador));
  const ordem = (a: string, b: string) => ids.indexOf(a) - ids.indexOf(b);
  return { ok: ok.sort(ordem), falhas: falhas.sort(ordem) };
}

/** Texto do aviso depois de marcar em lote. */
export function avisoLote(ok: number, falhas: number): string {
  const t = (n: number) => (n === 1 ? "1 tarefa" : `${n} tarefas`);
  if (!falhas) return `${t(ok)} ${ok === 1 ? "marcada" : "marcadas"} como ${ok === 1 ? "feita" : "feitas"}.`;
  if (!ok) return `Não foi possível marcar ${falhas === 1 ? "a tarefa" : `as ${falhas} tarefas`}. Tente de novo.`;
  return `${t(ok)} ${ok === 1 ? "marcada" : "marcadas"}; ${t(falhas)} ${falhas === 1 ? "falhou e continua selecionada" : "falharam e continuam selecionadas"}.`;
}
