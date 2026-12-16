/**
 * Texto da reunião pronta para baixar (e, depois, para legenda e cópia).
 * Sem imports, para os testes em scripts/ rodarem direto no Node, como csv.ts.
 * O relógio e a data repetem format.ts de propósito: o arquivo tem de bater com a tela.
 */

export type FalanteTxt = { label: string; name: string };
export type TrechoTxt = { speaker: string; startSec: number; text: string };
export type TarefaTxt = { text: string; owner: string | null; due: string | null; done: boolean };

export type ReuniaoTxt = {
  title: string;
  createdAt: string;
  summary?: string | null;
  decisions?: readonly string[] | null;
  tasks?: readonly TarefaTxt[] | null;
  speakers?: readonly FalanteTxt[] | null;
  segments?: readonly TrechoTxt[] | null;
};

/** Nome dado ao falante. Sem nome, "Falante 1" no lugar de SPEAKER_01. */
export function nomeFalante(falantes: readonly FalanteTxt[] | null | undefined, rotulo: string): string {
  const s = (falantes ?? []).find((x) => x.label === rotulo);
  if (s && !/^SPEAKER_/.test(s.name)) return s.name;
  return `Falante ${Number(rotulo.slice(-2)) || ""}`.trim();
}

/** Uma tarefa: [x] ou [ ], responsável e prazo só quando existem. */
export function formatarTarefa(tarefa: TarefaTxt, falantes: readonly FalanteTxt[] | null | undefined = []): string {
  const marca = tarefa.done ? "[x]" : "[ ]";
  const responsavel = nomeResponsavel(falantes, tarefa.owner);
  const prazo = tarefa.due?.trim() ? tarefa.due.trim() : "";
  const extra = [responsavel, prazo].filter(Boolean).join(" · ");
  return extra ? `${marca} ${tarefa.text} — ${extra}` : `${marca} ${tarefa.text}`;
}

/** Lista de decisões, ou "Nenhuma." quando não há nenhuma. */
export function formatarDecisoes(decisoes: readonly string[] | null | undefined): string {
  const itens = decisoes ?? [];
  if (!itens.length) return "Nenhuma.";
  return itens.map((d) => `- ${d}`).join("\n");
}

/** Transcrição no formato da tela: [mm:ss] Falante: fala. */
export function formatarTranscricao(
  trechos: readonly TrechoTxt[] | null | undefined,
  falantes: readonly FalanteTxt[] | null | undefined,
): string {
  const lista = trechos ?? [];
  if (!lista.length) return "Nenhuma.";
  return lista.map((s) => `[${relogio(s.startSec)}] ${nomeFalante(falantes, s.speaker)}: ${s.text}`).join("\n\n");
}

/** Decisões para copiar (#242): uma por linha, começando com "- ". Vazio quando não há nenhuma. */
export function copiarDecisoes(decisoes: readonly string[] | null | undefined): string {
  return (decisoes ?? []).map((d) => `- ${d}`).join("\n");
}

/** Tarefas para copiar (#242): "[x] texto (responsável · prazo)", com os parênteses só quando há um dos dois. */
export function copiarTarefas(tarefas: readonly TarefaTxt[] | null | undefined, falantes: readonly FalanteTxt[] | null | undefined = []): string {
  return (tarefas ?? [])
    .map((t) => {
      const extra = [nomeResponsavel(falantes, t.owner), t.due?.trim() ?? ""].filter(Boolean).join(" · ");
      return `${t.done ? "[x]" : "[ ]"} ${t.text}${extra ? ` (${extra})` : ""}`;
    })
    .join("\n");
}

export function reuniaoTxt(m: ReuniaoTxt): string {
  const falantes = m.speakers ?? [];
  const tarefas = m.tasks ?? [];
  const resumo = m.summary?.trim() ? m.summary.trim() : "Nenhuma.";
  const tarefasTxt = tarefas.length ? tarefas.map((t) => formatarTarefa(t, falantes)).join("\n") : "Nenhuma.";
  return [
    m.title,
    "",
    dataExtenso(m.createdAt),
    "",
    secao("Resumo", resumo),
    "",
    secao("Decisões", formatarDecisoes(m.decisions)),
    "",
    secao("Tarefas", tarefasTxt),
    "",
    secao("Transcrição", formatarTranscricao(m.segments, falantes)),
    "",
  ].join("\n");
}

/** Mesmo slug do botão hoje: letras e números, o resto vira hífen, em minúsculas. */
export function nomeArquivo(titulo: string, extensao: string): string {
  const slug = titulo.replace(/[^\p{L}\p{N}]+/gu, "-").toLowerCase();
  return `${slug}.${extensao.replace(/^\./, "")}`;
}

function nomeResponsavel(falantes: readonly FalanteTxt[] | null | undefined, owner: string | null): string {
  if (!owner?.trim()) return "";
  return /^SPEAKER_/.test(owner) ? nomeFalante(falantes, owner) : owner.trim();
}

function secao(titulo: string, corpo: string): string {
  return `${titulo}\n${corpo}`;
}

function relogio(sec: number): string {
  const s = Math.max(0, Math.floor(sec));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const ss = s % 60;
  const p = (n: number) => String(n).padStart(2, "0");
  return h > 0 ? `${h}:${p(m)}:${p(ss)}` : `${p(m)}:${p(ss)}`;
}

function dataExtenso(iso: string): string {
  const d = new Date(iso);
  const long = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"][d.getDay()];
  const months = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
  const hm = `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  return `${long[0].toUpperCase()}${long.slice(1)}, ${d.getDate()} de ${months[d.getMonth()]} de ${d.getFullYear()} · ${hm}`;
}
