import { test } from "node:test";
import assert from "node:assert/strict";
import { TITULO_MAX, limparTituloDaAba, normalizarTitulo, tituloPadrao, tituloSugerido } from "../src/titulo";

test("limpa o nome da plataforma do título da aba", () => {
  assert.equal(limparTituloDaAba("Planejamento Q1 - Google Meet"), "Planejamento Q1");
  assert.equal(limparTituloDaAba("Meet – Daily do time"), "Daily do time");
  assert.equal(limparTituloDaAba("Meet - Revisão de design"), "Revisão de design");
  assert.equal(limparTituloDaAba("Kickoff cliente X | Microsoft Teams"), "Kickoff cliente X");
  assert.equal(limparTituloDaAba("(3) Kickoff cliente X | Microsoft Teams"), "Kickoff cliente X");
  assert.equal(limparTituloDaAba("Entrevista Ana - Zoom"), "Entrevista Ana");
  assert.equal(limparTituloDaAba("  Daily   do  time  "), "Daily do time");
});

test("sem nome de reunião na aba, não sugere nada", () => {
  assert.equal(limparTituloDaAba("Meet - abc-defg-hij"), null);
  assert.equal(limparTituloDaAba("Google Meet"), null);
  assert.equal(limparTituloDaAba("(2) Chat | Microsoft Teams"), null);
  assert.equal(limparTituloDaAba("Microsoft Teams"), null);
  assert.equal(limparTituloDaAba("Zoom"), null);
  assert.equal(limparTituloDaAba("Reunião Zoom"), null);
  assert.equal(limparTituloDaAba("812 3456 7890 - Zoom"), null);
  assert.equal(limparTituloDaAba(""), null);
  assert.equal(limparTituloDaAba(undefined), null);
});

test("sugestão cai no padrão de sempre", () => {
  const padrao = tituloPadrao("Daily", new Date(2026, 11, 15));
  assert.equal(padrao, "Daily · 15/12/2026");
  assert.equal(tituloSugerido("Meet - abc-defg-hij", padrao), padrao);
  assert.equal(tituloSugerido("Sprint review - Google Meet", padrao), "Sprint review");
});

test("normalizarTitulo corta em 120 e vazio volta ao padrão", () => {
  assert.equal(normalizarTitulo("  ", "Padrão"), "Padrão");
  assert.equal(normalizarTitulo("  Minha   reunião ", "Padrão"), "Minha reunião");
  assert.equal(normalizarTitulo("a".repeat(200), "Padrão").length, TITULO_MAX);
  assert.equal(limparTituloDaAba("b".repeat(200) + " - Google Meet")!.length, TITULO_MAX);
});
