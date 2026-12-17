import { test } from "node:test";
import assert from "node:assert/strict";
import { anuncioDoEstado, estadoDaPilula } from "../src/pilula-estado";

test("gravando: botão pausa", () => {
  assert.deepEqual(estadoDaPilula("recording"), { pausado: false, texto: "Ouvira gravando", acao: "pause", rotulo: "Pausar" });
});

test("pausado: texto Pausado e botão retoma", () => {
  assert.deepEqual(estadoDaPilula("paused"), { pausado: true, texto: "Pausado", acao: "resume", rotulo: "Retomar" });
});

test("#367: só a troca de estado é anunciada, uma vez", () => {
  assert.equal(anuncioDoEstado(null, "Ouvira gravando"), "Ouvira gravando");
  assert.equal(anuncioDoEstado("Ouvira gravando", "Ouvira gravando"), null);
  assert.equal(anuncioDoEstado("Ouvira gravando", "Pausado"), "Pausado");
  assert.equal(anuncioDoEstado("Pausado", "Ouvira gravando"), "Ouvira gravando");
});
