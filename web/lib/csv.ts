/**
 * CSV de tarefas para abrir certo no Excel em PT-BR e no Google Planilhas:
 * separador `;`, BOM UTF-8, linhas com CRLF e todos os campos entre aspas.
 * Sem imports, para os testes em scripts/ rodarem direto no Node.
 */

export type TarefaCsv = { text: string; owner: string | null; due: string | null; done: boolean; meetingTitle: string };

const FORMULA = /^[=+\-@\t\r]/;

/** Um campo entre aspas; quem começa com =, +, -, @ (ou tab) ganha um ' na frente para o Excel não ler como fórmula. */
export function campoCsv(valor: string): string {
  const v = FORMULA.test(valor) ? `'${valor}` : valor;
  return `"${v.replace(/"/g, '""')}"`;
}

/** Prazo em ISO (2026-12-10) vira 10/12/2026; texto livre ("Sexta", "hoje") fica como está. */
export function prazoCsv(due: string | null): string {
  if (!due) return "";
  const iso = /^(\d{4})-(\d{2})-(\d{2})/.exec(due.trim());
  return iso ? `${iso[3]}/${iso[2]}/${iso[1]}` : due.trim();
}

export function tarefasCsv(tarefas: TarefaCsv[]): string {
  const linhas = [["Tarefa", "Responsável", "Prazo", "Status", "Reunião"]].concat(
    tarefas.map((t) => [t.text, t.owner ?? "", prazoCsv(t.due), t.done ? "Concluída" : "Aberta", t.meetingTitle]),
  );
  return "﻿" + linhas.map((l) => l.map(campoCsv).join(";")).join("\r\n") + "\r\n";
}

/** ouvira-tarefas-AAAA-MM-DD.csv, com a data local de quem baixa. */
export function nomeCsvTarefas(hoje: Date = new Date()): string {
  const p = (n: number) => String(n).padStart(2, "0");
  return `ouvira-tarefas-${hoje.getFullYear()}-${p(hoje.getMonth() + 1)}-${p(hoje.getDate())}.csv`;
}
