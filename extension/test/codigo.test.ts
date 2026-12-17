import { test } from "node:test";
import assert from "node:assert/strict";
import { distribuirDigitos } from "../src/codigo";

const vazio = ["", "", "", "", "", ""];

test("código inteiro na primeira caixa vai para as seis caixas", () => {
  const r = distribuirDigitos(vazio, 0, "123456");
  assert.deepEqual(r.valores, ["1", "2", "3", "4", "5", "6"]);
  assert.equal(r.foco, 5);
});

test("código inteiro em qualquer caixa começa na primeira", () => {
  assert.deepEqual(distribuirDigitos(vazio, 3, "654321").valores, ["6", "5", "4", "3", "2", "1"]);
});

test("ignora o que não é dígito e corta o que passar de seis", () => {
  assert.deepEqual(distribuirDigitos(vazio, 0, "12 34-56789").valores, ["1", "2", "3", "4", "5", "6"]);
});

test("pedaço do código continua da caixa onde caiu e mantém as outras", () => {
  const r = distribuirDigitos(["1", "2", "", "", "", "9"], 2, "34");
  assert.deepEqual(r.valores, ["1", "2", "3", "4", "", "9"]);
  assert.equal(r.foco, 4);
});

test("pedaço que passa da última caixa para nela", () => {
  const r = distribuirDigitos(vazio, 4, "789");
  assert.deepEqual(r.valores, ["", "", "", "", "7", "8"]);
  assert.equal(r.foco, 5);
});

test("sem dígitos não muda nada", () => {
  const r = distribuirDigitos(["1", "", "", "", "", ""], 1, "ab");
  assert.deepEqual(r.valores, ["1", "", "", "", "", ""]);
  assert.equal(r.foco, 1);
});
