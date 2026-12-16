import { test } from "node:test";
import assert from "node:assert/strict";
import { FILTROS_PADRAO, lerFiltros, montarFiltros } from "../lib/filtrosReunioes.ts";

const ler = (s) => lerFiltros(new URLSearchParams(s));

test("sem nada no endereço, tudo no padrão", () => {
  assert.deepEqual(ler(""), FILTROS_PADRAO);
  assert.equal(montarFiltros(FILTROS_PADRAO), "");
});

test("lê e monta todos os filtros (ida e volta)", () => {
  const s = "q=or%C3%A7amento+Q1&status=DONE&escopo=equipe%3A7f3c-1a&periodo=30&ordem=titulo";
  const f = ler(s);
  assert.deepEqual(f, { q: "orçamento Q1", status: "DONE", scope: "equipe:7f3c-1a", period: 30, sort: "titulo" });
  assert.equal(montarFiltros(f), s);
});

test("valor inválido vira o padrão, sem erro", () => {
  assert.deepEqual(ler("status=QUALQUER&escopo=outra&periodo=15&ordem=aleatoria"), FILTROS_PADRAO);
  assert.equal(ler("escopo=equipe:").scope, "minhas");
  assert.equal(ler("escopo=equipe:a/b").scope, "minhas");
  assert.equal(ler("periodo=7").period, 7);
});

test("busca só com espaços não vai para o endereço", () => {
  assert.equal(montarFiltros({ ...FILTROS_PADRAO, q: "   " }), "");
});
