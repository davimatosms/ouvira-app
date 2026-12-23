/**
 * Texto da reunião pronta para baixar, como texto ou legenda (.srt e .vtt).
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

/** Falante ainda sem nome: a API manda "Falante 1"; dados antigos mandam o rótulo "SPEAKER_01". */
export const semNome = (nome: string): boolean => /^(Falante \d+|SPEAKER_\d+)$/.test(nome);

/**
 * Renomear um falante: só ele vai para a API (mandar a lista toda gravava "Falante N" como nome dos outros, #508).
 * Nome vazio limpa o nome; a lista otimista mostra o "Falante N" pela posição, como a API numera.
 */
export function renomearFalante<T extends FalanteTxt>(falantes: readonly T[], rotulo: string, nome: string): { envio: T[]; lista: T[] } {
  const novo = nome.trim();
  return {
    envio: falantes.filter((s) => s.label === rotulo).map((s) => ({ ...s, name: novo })),
    lista: falantes.map((s, i) => (s.label === rotulo ? { ...s, name: novo || `Falante ${i + 1}` } : s)),
  };
}

/** Primeiro nome para botão de filtro; "Falante 2" fica inteiro. */
export const nomeCurto = (nome: string): string => (semNome(nome) ? nome : nome.split(" ")[0]);

/** Nome dado ao falante. Sem nome, "Falante 1" no lugar de SPEAKER_01. */
export function nomeFalante(falantes: readonly FalanteTxt[] | null | undefined, rotulo: string): string {
  const s = (falantes ?? []).find((x) => x.label === rotulo);
  if (s && !/^SPEAKER_/.test(s.name)) return s.name;
  return `Falante ${Number(rotulo.slice(-2)) || ""}`.trim();
}

/** Prazo ISO (2026-12-10) vira 10/12/2026; texto livre fica. Repete prazoCsv de csv.ts (este arquivo não importa nada). */
function dataPrazo(due: string | null): string {
  return (due?.trim() ?? "").replace(/^(\d{4})-(\d{2})-(\d{2}).*/, "$3/$2/$1");
}

/** Uma tarefa: [x] ou [ ], responsável e prazo só quando existem. */
export function formatarTarefa(tarefa: TarefaTxt, falantes: readonly FalanteTxt[] | null | undefined = []): string {
  const marca = tarefa.done ? "[x]" : "[ ]";
  const responsavel = nomeResponsavel(falantes, tarefa.owner);
  const prazo = dataPrazo(tarefa.due);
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
      const extra = [nomeResponsavel(falantes, t.owner), dataPrazo(t.due)].filter(Boolean).join(" · ");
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

export type TrechoLegenda = TrechoTxt & { endSec?: number | null };
export type ReuniaoLegenda = { speakers?: readonly FalanteTxt[] | null; segments?: readonly TrechoLegenda[] | null };

type Deixa = { inicio: number; fim: number; texto: string };

/**
 * Uma deixa por trecho, na ordem do tempo, com "Falante: fala".
 * Trecho sem fim depois do início acaba no começo do próximo, ou 2 s depois no último.
 */
function deixas(m: ReuniaoLegenda): Deixa[] {
  const falantes = m.speakers ?? [];
  const lista = [...(m.segments ?? [])]
    .filter((s) => s.text?.trim())
    .map((s, i) => ({ s, i }))
    .sort((a, b) => a.s.startSec - b.s.startSec || a.i - b.i)
    .map(({ s }) => s);
  return lista.map((s, i) => {
    const inicio = Math.max(0, s.startSec);
    const proximo = lista[i + 1]?.startSec;
    let fim = typeof s.endSec === "number" && s.endSec > inicio ? s.endSec : proximo !== undefined && proximo > inicio ? proximo : inicio + 2;
    if (fim <= inicio) fim = inicio + 2;
    const texto = `${nomeFalante(falantes, s.speaker)}: ${s.text.trim().replace(/\s*\n+\s*/g, " ")}`;
    return { inicio, fim, texto };
  });
}

/** HH:MM:SS,mmm (SRT) ou HH:MM:SS.mmm (VTT). */
export function tempoLegenda(sec: number, separador: "," | "."): string {
  const ms = Math.max(0, Math.round(sec * 1000));
  const p = (n: number, d = 2) => String(n).padStart(d, "0");
  const h = Math.floor(ms / 3_600_000);
  const m = Math.floor((ms % 3_600_000) / 60_000);
  const s = Math.floor((ms % 60_000) / 1000);
  return `${p(h)}:${p(m)}:${p(s)}${separador}${p(ms % 1000, 3)}`;
}

/** Legenda SubRip: número, tempos com vírgula, texto e linha em branco. */
export function transcricaoSrt(m: ReuniaoLegenda): string {
  return deixas(m)
    .map((d, i) => `${i + 1}\n${tempoLegenda(d.inicio, ",")} --> ${tempoLegenda(d.fim, ",")}\n${d.texto}\n`)
    .join("\n");
}

/** Legenda WebVTT: começa com WEBVTT, tempos com ponto. "-->" no texto viraria tempo, então vira "->". */
export function transcricaoVtt(m: ReuniaoLegenda): string {
  const corpo = deixas(m).map((d) => `${tempoLegenda(d.inicio, ".")} --> ${tempoLegenda(d.fim, ".")}\n${d.texto.replace(/-->/g, "->")}\n`);
  return ["WEBVTT\n", ...corpo].join("\n");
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
