import assert from "node:assert/strict";
import { test } from "node:test";
import { resultadoEnvio } from "../lib/envioTranscricao.ts";

test("diz quantos foram e quantos ficaram de fora, sem citar endereço", () => {
  assert.deepEqual(resultadoEnvio({ sent: 2, skipped: 0, limit: null }), { tone: "ok", texto: "Pedido de envio registrado para 2 pessoas." });
  const um = resultadoEnvio({ sent: 1, skipped: 1, limit: null });
  assert.match(um.texto, /^Pedido de envio registrado para 1 pessoa\. 1 endereço ficou de fora/);
  assert.equal(um.tone, "ok");
});

test("nada novo e limite atingido viram aviso", () => {
  assert.equal(resultadoEnvio({ sent: 0, skipped: 2, limit: null }).tone, "warn");
  const limite = resultadoEnvio({ sent: 1, skipped: 3, limit: "DAY" });
  assert.equal(limite.tone, "warn");
  assert.match(limite.texto, /limite de envios de hoje acabou; dá para enviar amanhã/);
});

test("limite da reunião não promete amanhã", () => {
  const { texto } = resultadoEnvio({ sent: 0, skipped: 1, limit: "MEETING" });
  assert.match(texto, /limite de 50 destinatários/);
  assert.doesNotMatch(texto, /amanhã/);
});
