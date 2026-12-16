import { test } from "node:test";
import assert from "node:assert/strict";
import { estadoDaPilula } from "../src/pilula-estado";

test("gravando: botão pausa", () => {
  assert.deepEqual(estadoDaPilula("recording"), { pausado: false, texto: "Ouvira gravando", acao: "pause", rotulo: "Pausar" });
});

test("pausado: texto Pausado e botão retoma", () => {
  assert.deepEqual(estadoDaPilula("paused"), { pausado: true, texto: "Pausado", acao: "resume", rotulo: "Retomar" });
});
