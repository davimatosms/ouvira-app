// #195: quando o aviso de "sem som" liga e desliga.
import { test } from "node:test";
import assert from "node:assert/strict";
import { DetectorSilencio, LIMIAR_SOM, nivelRms } from "../src/silencio";

/** Mede um nível por segundo, de `de` até `ate` segundos, e devolve a última resposta. */
const medirPor = (d: DetectorSilencio, rms: number, de: number, ate: number) => {
  let r = false;
  for (let s = de; s <= ate; s++) r = d.medir(rms, s * 1000);
  return r;
};

test("60 s seguidos de silêncio ligam o aviso; 59 s ainda não", () => {
  const d = new DetectorSilencio();
  assert.equal(medirPor(d, 0, 0, 59), false);
  assert.equal(d.medir(0, 60_000), true);
});

test("som de volta desliga o aviso na hora e zera a conta", () => {
  const d = new DetectorSilencio();
  assert.equal(medirPor(d, 0, 0, 70), true);
  assert.equal(d.medir(0.2, 71_000), false);
  assert.equal(medirPor(d, 0, 72, 130), false); // 58 s de silêncio depois do som
});

test("ruído baixo conta como silêncio; fala conta como som", () => {
  const d = new DetectorSilencio();
  assert.equal(medirPor(d, LIMIAR_SOM / 2, 0, 60), true);
  const ruido = Float32Array.from({ length: 2048 }, (_, i) => (i % 2 ? 1 : -1) * 0.002);
  const fala = Float32Array.from({ length: 2048 }, (_, i) => 0.3 * Math.sin(i / 8));
  assert.ok(nivelRms(ruido) < LIMIAR_SOM);
  assert.ok(nivelRms(fala) > LIMIAR_SOM);
  assert.equal(nivelRms(new Float32Array()), 0);
});

test("pausa não conta como silêncio", () => {
  const d = new DetectorSilencio();
  medirPor(d, 0, 0, 40);
  d.reiniciar();
  assert.equal(medirPor(d, 0, 100, 140), false);
});
