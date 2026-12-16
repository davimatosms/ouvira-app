import { test } from "node:test";
import assert from "node:assert/strict";
import { precisaRenovar, travaAtiva, vencimentoDoToken } from "../lib/sessao.ts";

const b64url = (o) => Buffer.from(JSON.stringify(o)).toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const jwt = (payload) => `${b64url({ alg: "HS256" })}.${b64url(payload)}.assinatura`;
const DIA = 24 * 3600 * 1000;
const agora = Date.UTC(2026, 11, 16, 12);

test("lê o exp do JWT (base64url, sem padding)", () => {
  assert.equal(vencimentoDoToken(jwt({ sub: "1", exp: 1800000000 })), 1800000000000);
  assert.equal(vencimentoDoToken(jwt({ sub: "ção?>", exp: 1800000001 })), 1800000001000);
  assert.equal(vencimentoDoToken(jwt({ sub: "1" })), null);
  assert.equal(vencimentoDoToken("demo-token"), null);
  assert.equal(vencimentoDoToken("a.%%%.c"), null);
});

test("renova só quando faltam menos de 3 dias e o token ainda vale", () => {
  const vence = (ms) => jwt({ exp: Math.floor((agora + ms) / 1000) });
  assert.equal(precisaRenovar(vence(2 * DIA), agora), true);
  assert.equal(precisaRenovar(vence(60 * 1000), agora), true);
  assert.equal(precisaRenovar(vence(4 * DIA), agora), false);
  assert.equal(precisaRenovar(vence(-60 * 1000), agora), false);
  assert.equal(precisaRenovar("demo-token", agora), false);
  assert.equal(precisaRenovar(null, agora), false);
});

test("trava entre abas dura 30 segundos", () => {
  assert.equal(travaAtiva(String(agora - 5000), agora), true);
  assert.equal(travaAtiva(String(agora - 31000), agora), false);
  assert.equal(travaAtiva(null, agora), false);
  assert.equal(travaAtiva("lixo", agora), false);
  assert.equal(travaAtiva(String(agora + 60000), agora), false);
});
