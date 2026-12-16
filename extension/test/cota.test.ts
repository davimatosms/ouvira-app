// #215: aviso na pílula quando a cota do mês está acabando.
import { test } from "node:test";
import assert from "node:assert/strict";
import { AVISO_INICIAL, avisoDaCota, lerCota, minutosRestantes } from "../src/cota";

const cota = (used: number, limit: number | null) => ({ minutesUsed: used, minutesLimit: limit });

test("faltando mais de 10 min não avisa; ao cruzar 10 avisa uma vez", () => {
  const livre = cota(290, 300);
  assert.equal(minutosRestantes(livre, 0), 10);
  assert.equal(avisoDaCota(AVISO_INICIAL, minutosRestantes(cota(289, 300), 0)).texto, null);

  let aviso = avisoDaCota(AVISO_INICIAL, minutosRestantes(livre, 0));
  assert.equal(aviso.texto, "Faltam 10 min do seu plano");
  const perto = aviso;
  aviso = avisoDaCota(aviso, minutosRestantes(livre, 60_000));
  aviso = avisoDaCota(aviso, minutosRestantes(livre, 5 * 60_000));
  assert.equal(aviso, perto);
});

test("ao chegar a 0 avisa de novo, e os ticks seguintes não repetem", () => {
  const livre = cota(290, 300);
  let aviso = avisoDaCota(AVISO_INICIAL, minutosRestantes(livre, 0));
  aviso = avisoDaCota(aviso, minutosRestantes(livre, 10 * 60_000));
  assert.equal(aviso.texto, "Faltam 0 min do seu plano");
  const acabou = aviso;
  assert.equal(avisoDaCota(aviso, minutosRestantes(livre, 11 * 60_000)), acabou);
  assert.equal(avisoDaCota(aviso, -1), acabou);
});

test("já estourou no início: só o aviso de cota acabada", () => {
  const aviso = avisoDaCota(AVISO_INICIAL, minutosRestantes(cota(300, 300), 0));
  assert.equal(aviso.texto, "Faltam 0 min do seu plano");
  assert.equal(avisoDaCota(aviso, 0), aviso);
});

test("quem já está em 3,2 min vê o teto, e o texto não muda nos ticks seguintes", () => {
  let aviso = avisoDaCota(AVISO_INICIAL, 3.2);
  assert.equal(aviso.texto, "Faltam 4 min do seu plano");
  assert.equal(avisoDaCota(aviso, 1.1), aviso);
});

test("plano sem limite nunca avisa", () => {
  const sem = cota(10_000, null);
  assert.equal(minutosRestantes(sem, 0), null);
  assert.equal(minutosRestantes(sem, 5 * 60 * 60_000), null);
  assert.equal(avisoDaCota(AVISO_INICIAL, null), AVISO_INICIAL);
});

test("leitura inválida ou ausente não vira aviso", () => {
  assert.equal(lerCota(null), null);
  assert.equal(lerCota({ minutesUsed: 10 }), null);
  assert.equal(lerCota({ minutesUsed: -1, minutesLimit: 300 }), null);
  assert.equal(lerCota({ minutesUsed: 10, minutesLimit: Number.NaN }), null);
  assert.deepEqual(lerCota({ minutesUsed: 290, minutesLimit: null }), cota(290, null));
  assert.deepEqual(lerCota({ minutesUsed: 290, minutesLimit: 300 }), cota(290, 300));
});

test("só o tempo gravado conta: a pausa, que fica fora de gravadoMs, não gasta cota", () => {
  const livre = cota(280, 300);
  const gravado = 4 * 60_000;
  assert.equal(avisoDaCota(AVISO_INICIAL, minutosRestantes(livre, gravado)).texto, null);
  assert.equal(avisoDaCota(AVISO_INICIAL, minutosRestantes(livre, gravado + 6 * 60_000)).texto, "Faltam 10 min do seu plano");
});
