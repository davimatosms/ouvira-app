import { test } from "node:test";
import assert from "node:assert/strict";
import { copiarDecisoes, copiarTarefas } from "../lib/exportarReuniao.ts";

const falantes = [
  { label: "SPEAKER_00", name: "Ana" },
  { label: "SPEAKER_01", name: "SPEAKER_01" },
];

test("copiarDecisoes: uma por linha com '- '", () => {
  assert.equal(copiarDecisoes(["Lançar em março", "Cortar o plano anual"]), "- Lançar em março\n- Cortar o plano anual");
  assert.equal(copiarDecisoes([]), "");
  assert.equal(copiarDecisoes(null), "");
});

test("copiarTarefas: marca, texto e (responsável · prazo) só quando existem", () => {
  const texto = copiarTarefas(
    [
      { text: "Mandar a proposta", owner: "SPEAKER_00", due: "sexta", done: false },
      { text: "Revisar contrato", owner: "Bruno", due: null, done: true },
      { text: "Ver orçamento", owner: null, due: "15/01", done: false },
      { text: "Ligar pro cliente", owner: null, due: "  ", done: false },
    ],
    falantes,
  );
  assert.equal(
    texto,
    ["[ ] Mandar a proposta (Ana · sexta)", "[x] Revisar contrato (Bruno)", "[ ] Ver orçamento (15/01)", "[ ] Ligar pro cliente"].join("\n"),
  );
});

test("copiarTarefas: falante sem nome vira 'Falante N'", () => {
  assert.equal(copiarTarefas([{ text: "Testar", owner: "SPEAKER_01", due: null, done: false }], falantes), "[ ] Testar (Falante 1)");
  assert.equal(copiarTarefas([], falantes), "");
});

test("copiarTarefas mostra prazo ISO como dd/mm/aaaa", () => {
  assert.equal(copiarTarefas([{ text: "Enviar convites", owner: null, due: "2026-12-25", done: false }]), "[ ] Enviar convites (25/12/2026)");
});
