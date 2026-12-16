import { test } from "node:test";
import assert from "node:assert/strict";
import { cursorDe, juntarPaginas } from "../lib/paginas.ts";

const r = (id, min) => ({ id, createdAt: new Date(Date.UTC(2026, 11, 15, 12, 0) - min * 60_000).toISOString() });

test("sem páginas extras devolve a primeira como veio", () => {
  const p = [r("a", 0), r("b", 1)];
  assert.equal(juntarPaginas(p, []), p);
});

test("junta a próxima página sem repetir", () => {
  const primeira = [r("a", 0), r("b", 1)];
  const antigas = [r("a", 0), r("b", 1), r("c", 2), r("d", 3)];
  assert.deepEqual(juntarPaginas(primeira, antigas).map((x) => x.id), ["a", "b", "c", "d"]);
});

test("reunião nova no topo não faz sumir a que saiu da primeira página", () => {
  // Antes: primeira = a, b; carregadas depois: c. Chega "n": a primeira passa a ser n, a.
  const antigas = [r("a", 0), r("b", 1), r("c", 2)];
  const primeira = [r("n", -1), r("a", 0)];
  assert.deepEqual(juntarPaginas(primeira, antigas).map((x) => x.id), ["n", "a", "b", "c"]);
});

test("reunião apagada da primeira página some da lista", () => {
  const antigas = [r("a", 0), r("b", 1), r("c", 2), r("d", 3)];
  const primeira = [r("a", 0), r("c", 2)]; // b foi apagada; c subiu para a primeira página
  assert.deepEqual(juntarPaginas(primeira, antigas).map((x) => x.id), ["a", "c", "d"]);
});

test("primeira página vazia limpa a lista", () => {
  assert.deepEqual(juntarPaginas([], [r("a", 0)]), []);
});

test("cursor vazio ou ausente quer dizer que acabou", () => {
  assert.equal(cursorDe(null), null);
  assert.equal(cursorDe(undefined), null);
  assert.equal(cursorDe("  "), null);
  assert.equal(cursorDe(" 7f3c "), "7f3c");
});
