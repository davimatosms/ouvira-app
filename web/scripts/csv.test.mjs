import { test } from "node:test";
import assert from "node:assert/strict";
import { campoCsv, nomeCsvTarefas, prazoCsv, tarefasCsv } from "../lib/csv.ts";

test("aspas dentro do texto são dobradas", () => {
  assert.equal(campoCsv('Revisar o "contrato"'), '"Revisar o ""contrato"""');
});

test("campos que começam com =, +, -, @ ou tab não viram fórmula", () => {
  assert.equal(campoCsv("=HYPERLINK(\"x\")"), '"\'=HYPERLINK(""x"")"');
  assert.equal(campoCsv("+55 11 9999"), "\"'+55 11 9999\"");
  assert.equal(campoCsv("-10%"), "\"'-10%\"");
  assert.equal(campoCsv("@Marina"), "\"'@Marina\"");
  assert.equal(campoCsv("\tcmd"), "\"'\tcmd\"");
  assert.equal(campoCsv("Enviar a ata"), '"Enviar a ata"');
});

test("ponto e vírgula e quebra de linha ficam dentro das aspas", () => {
  assert.equal(campoCsv("a; b\nc"), '"a; b\nc"');
});

test("prazo ISO vira dd/mm/aaaa e texto livre fica igual", () => {
  assert.equal(prazoCsv("2026-12-10"), "10/12/2026");
  assert.equal(prazoCsv("2026-12-10T00:00:00Z"), "10/12/2026");
  assert.equal(prazoCsv("Sexta"), "Sexta");
  assert.equal(prazoCsv(null), "");
});

test("arquivo com BOM, cabeçalho, ; e CRLF, com acentos", () => {
  const csv = tarefasCsv([
    { text: "Mandar a proposta", owner: "João", due: "2026-12-18", done: false, meetingTitle: "Reunião de vendas" },
    { text: "Revisão", owner: null, due: null, done: true, meetingTitle: "Daily" },
  ]);
  assert.ok(csv.startsWith("﻿"));
  assert.equal(
    csv.slice(1),
    '"Tarefa";"Responsável";"Prazo";"Status";"Reunião"\r\n' +
      '"Mandar a proposta";"João";"18/12/2026";"Aberta";"Reunião de vendas"\r\n' +
      '"Revisão";"";"";"Concluída";"Daily"\r\n',
  );
});

test("nome do arquivo com a data local", () => {
  assert.equal(nomeCsvTarefas(new Date(2026, 0, 5, 23, 59)), "ouvira-tarefas-2026-01-05.csv");
});
