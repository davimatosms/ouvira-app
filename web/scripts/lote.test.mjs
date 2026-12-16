import { test } from "node:test";
import assert from "node:assert/strict";
import { avisoLote, emLote } from "../lib/lote.ts";

test("separa o que deu certo do que falhou, na ordem pedida", async () => {
  const r = await emLote(["a", "b", "c", "d"], async (id) => {
    await new Promise((ok) => setTimeout(ok, id === "a" ? 5 : 1));
    if (id === "c") throw new Error("falhou");
  });
  assert.deepEqual(r, { ok: ["a", "b", "d"], falhas: ["c"] });
});

test("não passa do limite de chamadas ao mesmo tempo", async () => {
  let agora = 0, pico = 0;
  await emLote(Array.from({ length: 10 }, (_, i) => String(i)), async () => {
    agora++;
    pico = Math.max(pico, agora);
    await new Promise((ok) => setTimeout(ok, 2));
    agora--;
  }, 3);
  assert.equal(pico, 3);
});

test("lista vazia não chama nada", async () => {
  let chamadas = 0;
  assert.deepEqual(await emLote([], async () => { chamadas++; }), { ok: [], falhas: [] });
  assert.equal(chamadas, 0);
});

test("textos do aviso", () => {
  assert.equal(avisoLote(3, 0), "3 tarefas marcadas como feitas.");
  assert.equal(avisoLote(1, 0), "1 tarefa marcada como feita.");
  assert.equal(avisoLote(0, 2), "Não foi possível marcar as 2 tarefas. Tente de novo.");
  assert.equal(avisoLote(0, 1), "Não foi possível marcar a tarefa. Tente de novo.");
  assert.equal(avisoLote(2, 1), "2 tarefas marcadas; 1 tarefa falhou e continua selecionada.");
});
