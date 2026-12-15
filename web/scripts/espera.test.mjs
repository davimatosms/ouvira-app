import test from "node:test";
import assert from "node:assert/strict";
import { MSG_429, mensagem429, tempoDeEspera } from "../lib/espera.ts";

test("tempoDeEspera: segundos, minutos e horas, arredondando para cima", () => {
  assert.equal(tempoDeEspera("1"), "1 segundo");
  assert.equal(tempoDeEspera("40"), "40 segundos");
  assert.equal(tempoDeEspera("60"), "1 minuto");
  assert.equal(tempoDeEspera("61"), "2 minutos");
  assert.equal(tempoDeEspera("720"), "12 minutos");
  assert.equal(tempoDeEspera("3600"), "1 hora");
  assert.equal(tempoDeEspera(" 90 "), "2 minutos");
});

test("tempoDeEspera: data HTTP", () => {
  const agora = Date.parse("2026-12-15T19:00:00Z");
  assert.equal(tempoDeEspera("Tue, 15 Dec 2026 19:00:30 GMT", agora), "30 segundos");
  assert.equal(mensagem429(null, "Tue, 15 Dec 2026 19:12:00 GMT", undefined, agora), "Muitas tentativas seguidas. Você pode tentar de novo em 12 minutos.");
});

test("tempoDeEspera: sem cabeçalho, zero, passado ou lixo dá null", () => {
  for (const v of [null, undefined, "", "0", "-5", "abc", "Tue, 15 Dec 2020 19:00:30 GMT"]) assert.equal(tempoDeEspera(v), null, String(v));
});

test("mensagem429: usa a mensagem da API e diz quanto esperar", () => {
  assert.equal(
    mensagem429("Você enviou muitos áudios em pouco tempo. Espere um pouco e tente de novo.", "2400"),
    "Você enviou muitos áudios em pouco tempo. Espere um pouco e tente de novo. Você pode tentar de novo em 40 minutos.",
  );
  assert.equal(mensagem429(null, "40"), "Muitas tentativas seguidas. Você pode tentar de novo em 40 segundos.");
});

test("mensagem429: sem Retry-After segue o texto de hoje", () => {
  assert.equal(mensagem429("Qualquer coisa", null), MSG_429);
  assert.equal(mensagem429(undefined, "abc"), MSG_429);
  assert.equal(mensagem429("Do envio", null, "Do envio"), "Do envio");
});
