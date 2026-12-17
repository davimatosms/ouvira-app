import { test } from "node:test";
import assert from "node:assert/strict";
import { barraEnvio, NOME_BARRA_ENVIO, porcentagem } from "../src/barra-envio";

test("a barra tem papel, nome e valor para o leitor de tela", () => {
  const html = barraEnvio(40);
  assert.match(html, /role="progressbar"/);
  assert.match(html, new RegExp(`aria-label="${NOME_BARRA_ENVIO}"`));
  assert.match(html, /aria-valuenow="40"/);
  assert.match(html, /aria-valuemin="0"/);
  assert.match(html, /aria-valuemax="100"/);
  assert.match(html, /aria-valuetext="40%"/);
  assert.match(html, /width:40%/);
});

test("porcentagem fica entre 0 e 100, inteira", () => {
  assert.equal(porcentagem(0), 0);
  assert.equal(porcentagem(0.404), 40);
  assert.equal(porcentagem(1), 100);
  assert.equal(porcentagem(1.3), 100);
  assert.equal(porcentagem(-0.2), 0);
  assert.equal(porcentagem(Number.NaN), 0);
});
