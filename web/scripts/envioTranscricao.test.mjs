import assert from "node:assert/strict";
import { test } from "node:test";
import { resultadoEnvio } from "../lib/envioTranscricao.ts";

test("diz quantos foram e quantos ficaram de fora, sem citar endereço", () => {
  assert.deepEqual(resultadoEnvio({ sent: 2, skipped: 0, limitReached: false }), { tone: "ok", texto: "Transcrição enviada para 2 pessoas." });
  const um = resultadoEnvio({ sent: 1, skipped: 1, limitReached: false });
  assert.match(um.texto, /^Transcrição enviada para 1 pessoa\. 1 endereço ficou de fora/);
  assert.equal(um.tone, "ok");
});

test("nada novo e limite atingido viram aviso", () => {
  assert.equal(resultadoEnvio({ sent: 0, skipped: 2, limitReached: false }).tone, "warn");
  const limite = resultadoEnvio({ sent: 1, skipped: 3, limitReached: true });
  assert.equal(limite.tone, "warn");
  assert.match(limite.texto, /tente de novo amanhã/);
});
