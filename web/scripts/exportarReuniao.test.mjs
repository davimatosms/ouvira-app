import { test } from "node:test";
import assert from "node:assert/strict";
import { formatarDecisoes, formatarTarefa, formatarTranscricao, nomeArquivo, nomeFalante, renomearFalante, reuniaoTxt } from "../lib/exportarReuniao.ts";

const FALANTES = [
  { label: "SPEAKER_01", name: "Marina" },
  { label: "SPEAKER_02", name: "SPEAKER_02" },
];

function dataExtenso(iso) {
  const d = new Date(iso);
  const long = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"][d.getDay()];
  const months = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
  const hm = `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  return `${long[0].toUpperCase()}${long.slice(1)}, ${d.getDate()} de ${months[d.getMonth()]} de ${d.getFullYear()} · ${hm}`;
}

test("o texto traz título, data, resumo, decisões, tarefas e transcrição", () => {
  const iso = "2026-06-15T18:30:00.000Z";
  const txt = reuniaoTxt({
    title: "Planejamento",
    createdAt: iso,
    summary: "Fechamos o roteiro da semana.\n- Começar pela proposta",
    decisions: ["Enviar a proposta na sexta.", "Adiar o anúncio."],
    tasks: [
      { text: "Mandar a proposta", owner: "SPEAKER_01", due: "sexta", done: false },
      { text: "Revisar o contrato", owner: "João", due: null, done: true },
      { text: "Ligar para o cliente", owner: null, due: "10/12", done: false },
    ],
    speakers: FALANTES,
    segments: [
      { speaker: "SPEAKER_01", startSec: 12, text: "Vamos fechar a proposta." },
      { speaker: "SPEAKER_02", startSec: 75, text: "Eu reviso o contrato." },
      { speaker: "SPEAKER_01", startSec: 3661, text: "Combinado." },
    ],
  });

  assert.equal(
    txt,
    [
      "Planejamento",
      "",
      dataExtenso(iso),
      "",
      "Resumo",
      "Fechamos o roteiro da semana.\n- Começar pela proposta",
      "",
      "Decisões",
      "- Enviar a proposta na sexta.",
      "- Adiar o anúncio.",
      "",
      "Tarefas",
      "[ ] Mandar a proposta — Marina · sexta",
      "[x] Revisar o contrato — João",
      "[ ] Ligar para o cliente — 10/12",
      "",
      "Transcrição",
      "[00:12] Marina: Vamos fechar a proposta.",
      "",
      "[01:15] Falante 2: Eu reviso o contrato.",
      "",
      "[1:01:01] Marina: Combinado.",
      "",
    ].join("\n"),
  );
  assert.equal(txt.includes("SPEAKER_"), false);
});

test("reunião sem resumo, decisões, tarefas ou falas não quebra e marca Nenhuma.", () => {
  const txt = reuniaoTxt({
    title: "Vazia",
    createdAt: "2026-01-02T12:00:00.000Z",
    summary: "   ",
    decisions: [],
    tasks: null,
    speakers: [],
    segments: [],
  });
  assert.equal(txt.includes("Resumo\nNenhuma."), true);
  assert.equal(txt.includes("Decisões\nNenhuma."), true);
  assert.equal(txt.includes("Tarefas\nNenhuma."), true);
  assert.equal(txt.includes("Transcrição\nNenhuma."), true);
});

test("decisões vazias ou ausentes viram Nenhuma.", () => {
  assert.equal(formatarDecisoes([]), "Nenhuma.");
  assert.equal(formatarDecisoes(null), "Nenhuma.");
  assert.equal(formatarDecisoes(["Uma."]), "- Uma.");
});

test("tarefa sem responsável nem prazo fica só com o estado", () => {
  assert.equal(formatarTarefa({ text: "Anotar", owner: null, due: "  ", done: false }), "[ ] Anotar");
  assert.equal(formatarTarefa({ text: "Anotar", owner: "", due: null, done: true }), "[x] Anotar");
});

test("falante renomeado aparece pelo nome dado", () => {
  assert.equal(nomeFalante(FALANTES, "SPEAKER_01"), "Marina");
  assert.equal(nomeFalante(FALANTES, "SPEAKER_02"), "Falante 2");
  assert.equal(nomeFalante([], "SPEAKER_01"), "Falante 1");
  const linha = formatarTranscricao([{ speaker: "SPEAKER_01", startSec: 0, text: "Oi" }], FALANTES);
  assert.equal(linha, "[00:00] Marina: Oi");
});

test("nome do arquivo usa o mesmo slug de hoje", () => {
  assert.equal(nomeArquivo("Reunião de vendas", "txt"), "reunião-de-vendas.txt");
  assert.equal(nomeArquivo("Plano 2026!", ".txt"), "plano-2026-.txt");
  assert.equal(nomeArquivo("Áudio & vídeo", "txt"), "áudio-vídeo.txt");
  assert.equal(nomeArquivo("A  B", "txt"), "a-b.txt");
});

test("renomear manda só o falante editado; apagar o nome volta ao Falante N (#508)", () => {
  const falantes = [{ label: "SPEAKER_00", name: "Falante 1" }, { label: "SPEAKER_01", name: "Ana" }];
  assert.deepEqual(renomearFalante(falantes, "SPEAKER_01", "  "), {
    envio: [{ label: "SPEAKER_01", name: "" }],
    lista: [{ label: "SPEAKER_00", name: "Falante 1" }, { label: "SPEAKER_01", name: "Falante 2" }],
  });
  assert.deepEqual(renomearFalante(falantes, "SPEAKER_00", " Bia ").envio, [{ label: "SPEAKER_00", name: "Bia" }]);
});
