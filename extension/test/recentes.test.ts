// #196: a lista das últimas reuniões no popup.
import { test } from "node:test";
import assert from "node:assert/strict";
import { montarRecentes, quando, recentesDemo, type ReuniaoResumo } from "../src/recentes";

const agora = new Date(2026, 11, 15, 18, 0);
const em = (d: number, h: number, m = 0) => new Date(2026, 11, d, h, m).toISOString();
const lista: ReuniaoResumo[] = [
  { id: "3f2b8c1e-0000-4000-8000-000000000001", title: "Daily", createdAt: em(15, 9, 30), status: "PROCESSING" },
  { id: "3f2b8c1e-0000-4000-8000-000000000002", title: "1:1", createdAt: em(14, 16), status: "DONE" },
  { id: "3f2b8c1e-0000-4000-8000-000000000003", title: "  ", createdAt: em(12, 10), status: "FAILED" },
  { id: "3f2b8c1e-0000-4000-8000-000000000004", title: "Antiga", createdAt: em(1, 10), status: "DONE" },
];

test("só as 3 primeiras, com status em PT-BR e link para o app", () => {
  const r = montarRecentes(lista, "https://app.teste/", agora);
  assert.equal(r.length, 3);
  assert.deepEqual(r.map((x) => x.status), ["Processando", "Pronta", "Erro"]);
  assert.deepEqual(r.map((x) => x.tom), ["andamento", "ok", "erro"]);
  assert.equal(r[0]!.href, "https://app.teste/app/reuniao/?id=3f2b8c1e-0000-4000-8000-000000000001");
  assert.equal(r[2]!.titulo, "Reunião sem título");
});

test("fila e status desconhecido viram andamento", () => {
  const r = montarRecentes([{ ...lista[0]!, status: "QUEUED" }, { ...lista[0]!, status: "NOVO" }], "https://app.teste", agora);
  assert.deepEqual(r.map((x) => x.status), ["Na fila", "Processando"]);
});

test("data: hoje, ontem ou dia/mês, sempre com a hora", () => {
  assert.equal(quando(em(15, 9, 30), agora), "Hoje, 09:30");
  assert.equal(quando(em(14, 16), agora), "Ontem, 16:00");
  assert.equal(quando(em(12, 10), agora), "12/12, 10:00");
  assert.equal(quando("lixo", agora), "");
});

test("lista vazia não mostra nada; o demo tem 3 exemplos", () => {
  assert.deepEqual(montarRecentes([], "https://app.teste"), []);
  assert.equal(montarRecentes(recentesDemo(agora), "https://app.teste", agora).length, 3);
});
