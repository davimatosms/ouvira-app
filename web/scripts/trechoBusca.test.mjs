import { test } from "node:test";
import assert from "node:assert/strict";
import { lerTrecho, partesDestacadas, recortarTrecho } from "../lib/trechoBusca.ts";

test("lerTrecho aceita só texto com conteúdo", () => {
  assert.equal(lerTrecho("  orçamento   de\nmarço "), "orçamento de março");
  assert.equal(lerTrecho(null), undefined);
  assert.equal(lerTrecho(undefined), undefined);
  assert.equal(lerTrecho("   "), undefined);
  assert.equal(lerTrecho(42), undefined);
});

test("destaca todas as ocorrências sem diferenciar maiúsculas", () => {
  assert.deepEqual(partesDestacadas("Orçamento e mais orçamento.", "orçamento"), [
    { texto: "Orçamento", destaque: true },
    { texto: " e mais ", destaque: false },
    { texto: "orçamento", destaque: true },
    { texto: ".", destaque: false },
  ]);
});

test("termo com caracteres especiais é buscado como letras", () => {
  assert.deepEqual(partesDestacadas("custo (Q1) subiu", "(q1)"), [
    { texto: "custo ", destaque: false },
    { texto: "(Q1)", destaque: true },
    { texto: " subiu", destaque: false },
  ]);
});

test("sem termo ou sem ocorrência, nada é destacado", () => {
  assert.deepEqual(partesDestacadas("prazo de entrega", ""), [{ texto: "prazo de entrega", destaque: false }]);
  assert.deepEqual(partesDestacadas("prazo de entrega", "orçamento"), [{ texto: "prazo de entrega", destaque: false }]);
});

test("recorta texto longo em volta da palavra", () => {
  const longo = `${"a".repeat(300)} fornecedor ${"b".repeat(300)}`;
  const r = recortarTrecho(longo, "fornecedor");
  assert.ok(r.startsWith("…") && r.endsWith("…"));
  assert.ok(r.includes("fornecedor"));
  assert.ok(r.length <= 162);
  assert.equal(recortarTrecho("curto", "x"), "curto");
});
