import { test } from "node:test";
import assert from "node:assert/strict";
import { AVISO_COTA_MS, avisoCota } from "../src/cota";
import { cotaRestanteMs } from "../src/types";

const MIN = 60_000;

test("cotaRestanteMs: o que falta do mês, em ms", () => {
  assert.equal(cotaRestanteMs({ minutesUsed: 290, minutesLimit: 300 }), 10 * MIN);
  assert.equal(cotaRestanteMs({ minutesUsed: 0, minutesLimit: 300 }), 300 * MIN);
  assert.equal(cotaRestanteMs({ minutesUsed: 320, minutesLimit: 300 }), 0, "passou da cota: zero, não negativo");
});

test("cotaRestanteMs: plano sem limite ou sem dado não avisa", () => {
  assert.equal(cotaRestanteMs({ minutesUsed: 50, minutesLimit: 0 }), undefined);
  assert.equal(cotaRestanteMs({ minutesUsed: 50, minutesLimit: -1 }), undefined);
  assert.equal(cotaRestanteMs({ minutesUsed: 50, minutesLimit: Infinity }), undefined);
  assert.equal(cotaRestanteMs(null), undefined);
  assert.equal(cotaRestanteMs(undefined), undefined);
});

test("avisoCota: longe do fim não aparece", () => {
  assert.equal(avisoCota(300 * MIN, 0), null);
  assert.equal(avisoCota(30 * MIN, 19 * MIN), null, "faltam 11 min");
  assert.equal(avisoCota(undefined, 9_999 * MIN), null, "sem limite nunca avisa");
});

test("avisoCota: com 10 min ou menos, diz quanto falta (arredondado para cima)", () => {
  assert.equal(avisoCota(AVISO_COTA_MS, 0), "Faltam 10 min do seu plano");
  assert.equal(avisoCota(30 * MIN, 25 * MIN + 30_000), "Faltam 5 min do seu plano", "4 min 30 s viram 5");
  assert.equal(avisoCota(10 * MIN, 9 * MIN + 1_000), "Falta 1 min do seu plano");
});

test("avisoCota: quando acaba, avisa de novo sem parar a gravação", () => {
  const fim = "Os minutos do seu plano acabaram. A gravação continua.";
  assert.equal(avisoCota(10 * MIN, 10 * MIN), fim);
  assert.equal(avisoCota(10 * MIN, 45 * MIN), fim);
  assert.equal(avisoCota(0, 0), fim, "começou já sem minutos");
});
