import { test } from "node:test";
import assert from "node:assert/strict";
import { ESPERA_REENVIO_MS, segundosParaReenviar, textoReenvio } from "../src/reenvio";

test("logo depois de pedir o código mostra 1:00, não 0:60", () => {
  const agora = 1_000_000;
  const s = segundosParaReenviar(agora + ESPERA_REENVIO_MS, agora);
  assert.equal(s, 60);
  assert.equal(textoReenvio(s), "Reenviar em 1:00");
});

test("conta em minutos e segundos", () => {
  assert.equal(textoReenvio(59), "Reenviar em 0:59");
  assert.equal(textoReenvio(9), "Reenviar em 0:09");
  assert.equal(textoReenvio(1), "Reenviar em 0:01");
  assert.equal(textoReenvio(125), "Reenviar em 2:05");
});

test("segundos arredondam para cima e nunca ficam negativos", () => {
  assert.equal(segundosParaReenviar(10_500, 10_000), 1);
  assert.equal(segundosParaReenviar(10_000, 10_000), 0);
  assert.equal(segundosParaReenviar(5_000, 10_000), 0);
  assert.equal(textoReenvio(-3), "Reenviar em 0:00");
});
