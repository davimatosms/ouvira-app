import { test } from "node:test";
import assert from "node:assert/strict";
import { focoParaRestaurar } from "../src/foco";

const na = (...ids: string[]) => (id: string) => ids.includes(id);

test("Pausar vira Retomar no mesmo botão: o foco volta para ele", () => {
  assert.equal(focoParaRestaurar("pausar", na("pausar", "parar"), true), "pausar");
});

test("o controle sumiu (mudou de tela): não força foco", () => {
  assert.equal(focoParaRestaurar("parar", na("abrir", "outra"), true), null);
});

test("sem foco antes, ou foco já em outro lugar: não mexe", () => {
  assert.equal(focoParaRestaurar(null, na("pausar"), true), null);
  assert.equal(focoParaRestaurar("pausar", na("pausar"), false), null);
});
