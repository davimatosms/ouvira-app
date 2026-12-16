// #253: medidor de volume na pílula. O nível vai no máximo 4 vezes por segundo; as barrinhas seguem o volume.
import { test } from "node:test";
import assert from "node:assert/strict";
import { ENVIAR_NIVEL_A_CADA_MS, LimitadorNivel } from "../src/medidor";
import { BARRAS, barrasAcesas } from "../src/pilula-medidor";

test("no máximo 4 envios por segundo", () => {
  assert.equal(ENVIAR_NIVEL_A_CADA_MS, 250);
  const l = new LimitadorNivel();
  let enviados = 0;
  for (let t = 0; t < 1000; t += 10) if (l.pode(t)) enviados++; // medidor tentando a cada 10 ms
  assert.equal(enviados, 4);
});

test("o primeiro nível vai na hora e o seguinte só depois de 250 ms", () => {
  const l = new LimitadorNivel();
  assert.equal(l.pode(5_000), true);
  assert.equal(l.pode(5_249), false);
  assert.equal(l.pode(5_250), true);
});

test("reiniciar (nova gravação) libera o envio na hora", () => {
  const l = new LimitadorNivel();
  l.pode(1_000);
  l.reiniciar();
  assert.equal(l.pode(1_001), true);
});

test("silêncio apaga todas as barrinhas", () => {
  assert.equal(barrasAcesas(0), 0);
  assert.equal(barrasAcesas(0.004), 0);
  assert.equal(barrasAcesas(Number.NaN), 0);
});

test("som baixo acende uma barra e som alto acende todas", () => {
  assert.equal(barrasAcesas(0.006), 1);
  assert.equal(barrasAcesas(0.2), BARRAS);
  assert.equal(barrasAcesas(1), BARRAS);
});

test("mais volume nunca acende menos barras", () => {
  let antes = 0;
  for (let rms = 0.001; rms <= 1; rms *= 1.2) {
    const n = barrasAcesas(rms);
    assert.ok(n >= antes && n <= BARRAS);
    antes = n;
  }
});
