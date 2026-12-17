import { test } from "node:test";
import assert from "node:assert/strict";
import { BARRAS, barrasAcesas } from "../src/pilula-medidor";

const rmsDeDb = (db: number) => 10 ** (db / 20);

test("silêncio e abaixo do limiar apagam todas as barras", () => {
  assert.equal(barrasAcesas(0), 0);
  assert.equal(barrasAcesas(0.004), 0);
  assert.equal(barrasAcesas(-0.5), 0);
});

test("valores que não são número apagam todas as barras", () => {
  assert.equal(barrasAcesas(Number.NaN), 0);
  assert.equal(barrasAcesas(Number.POSITIVE_INFINITY), 0);
  assert.equal(barrasAcesas(Number.NEGATIVE_INFINITY), 0);
});

test("logo acima do limiar acende uma barra", () => {
  assert.equal(barrasAcesas(0.005), 1);
  assert.equal(barrasAcesas(rmsDeDb(-46)), 1);
});

test("voz alta acende todas, e nunca passa de BARRAS", () => {
  assert.equal(barrasAcesas(rmsDeDb(-16)), BARRAS);
  assert.equal(barrasAcesas(rmsDeDb(-3)), BARRAS);
  assert.equal(barrasAcesas(1), BARRAS);
  assert.equal(barrasAcesas(5), BARRAS);
});

test("sobe uma barra a cada faixa de volume, sem pular", () => {
  const valores = [-40, -32, -24, -17].map((db) => barrasAcesas(rmsDeDb(db)));
  assert.deepEqual(valores, [1, 2, 3, 4]);
  let anterior = 0;
  for (let db = -46; db <= -16; db += 0.5) {
    const n = barrasAcesas(rmsDeDb(db));
    assert.ok(n >= anterior && n - anterior <= 1, `em ${db} dB foi de ${anterior} para ${n}`);
    anterior = n;
  }
});
