import assert from "node:assert/strict";
import { test } from "node:test";
import { motivoDaEspera, saldoQueVale } from "../lib/usage.ts";

const me = (minutesUsed, minutesToday) => ({ usage: { minutesUsed, minutesLimit: 300, minutesToday, dailyLimit: 90 } });

test("vale o menor saldo: mês esgotado não fala em minutos de hoje (#524)", () => {
  assert.deepEqual(saldoQueVale(me(300, 0)), { minutos: 0, periodo: "mes" });
  assert.deepEqual(saldoQueVale(me(280, 0)), { minutos: 20, periodo: "mes" });
  assert.deepEqual(saldoQueVale(me(10, 10)), { minutos: 80, periodo: "dia" });
  assert.equal(saldoQueVale(null), null);
});

test("só explica a espera quando ela passa de alguns minutos (#524)", () => {
  assert.equal(motivoDaEspera("em alguns minutos"), null);
  assert.equal(motivoDaEspera(undefined), null);
  assert.match(motivoDaEspera("amanhã cedo"), /limite/);
});
