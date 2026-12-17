import { test } from "node:test";
import assert from "node:assert/strict";
import { ligacaoViva } from "../src/pilula-orfa";

test("com o id da extensão, a ligação está viva", () => {
  assert.equal(ligacaoViva({ id: "abcdefghijklmnop" }), true);
});

test("extensão atualizada ou recarregada: sem id, sem runtime ou erro ao ler", () => {
  assert.equal(ligacaoViva({}), false);
  assert.equal(ligacaoViva({ id: "" }), false);
  assert.equal(ligacaoViva(undefined), false);
  const quebrado = { get id(): string { throw new Error("Extension context invalidated."); } };
  assert.equal(ligacaoViva(quebrado), false);
});
