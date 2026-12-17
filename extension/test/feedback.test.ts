import { test } from "node:test";
import assert from "node:assert/strict";
import { contextoFeedback, erroDoFeedback, FEEDBACK_MAX } from "../src/feedback";

test("#473: o contexto leva a versão e a plataforma da aba", () => {
  assert.equal(contextoFeedback("0.3.0", "https://meet.google.com/abc-defg-hij"), "extensao 0.3.0 · meet");
  assert.equal(contextoFeedback("0.3.0", "https://teams.microsoft.com/l/meetup-join/x"), "extensao 0.3.0 · teams");
  assert.equal(contextoFeedback("0.3.0", "https://us02web.zoom.us/wc/123"), "extensao 0.3.0 · zoom");
});

test("#473: fora de uma reunião, o endereço da aba não vai junto", () => {
  assert.equal(contextoFeedback("0.3.0", "https://exemplo.com/pagina-secreta"), "extensao 0.3.0 · fora de reunião");
  assert.equal(contextoFeedback("0.3.0", undefined), "extensao 0.3.0 · fora de reunião");
  assert.equal(contextoFeedback("0.3.0", "chrome://extensions"), "extensao 0.3.0 · fora de reunião");
});

test("#473: o contexto cabe no limite da API (100 caracteres)", () => {
  assert.ok(contextoFeedback("9".repeat(200), "https://meet.google.com/x").length <= 100);
});

test("#473: texto vazio ou longo demais não vai", () => {
  assert.equal(erroDoFeedback("   "), "Escreva seu feedback.");
  assert.equal(erroDoFeedback("a".repeat(FEEDBACK_MAX + 1)), `O feedback pode ter até ${FEEDBACK_MAX} caracteres.`);
  assert.equal(erroDoFeedback("O botão de pausar não respondeu."), "");
});
