import { test } from "node:test";
import assert from "node:assert/strict";
import { agruparPorSerie, frequenciaSerie } from "../lib/agendaSeries.ts";

// 2026-12-14 é segunda-feira; horários ao meio-dia evitam virar o dia em qualquer fuso.
const dia = (d) => `2026-12-${String(d).padStart(2, "0")}T12:00:00`;

test("frequenciaSerie reconhece diária, dias úteis, semanal e quinzenal", () => {
  assert.equal(frequenciaSerie([dia(14), dia(15), dia(16)]), "Diária");
  assert.equal(frequenciaSerie([dia(17), dia(18), dia(21), dia(22)]), "Dias úteis");
  assert.equal(frequenciaSerie([dia(1), dia(8), dia(15)]), "Semanal");
  assert.equal(frequenciaSerie([dia(1), dia(15)]), "A cada 2 semanas");
});

test("frequenciaSerie diz só que repete quando não dá para saber", () => {
  assert.equal(frequenciaSerie([dia(14)]), "Repete");
  assert.equal(frequenciaSerie([dia(14), dia(16), dia(21)]), "Repete");
});

test("agruparPorSerie junta as datas da série numa linha e deixa a reunião avulsa sozinha", () => {
  const itens = agruparPorSerie([
    { id: "b", startsAt: dia(15), seriesId: "daily" },
    { id: "x", startsAt: dia(14), seriesId: null },
    { id: "a", startsAt: dia(14), seriesId: "daily" },
    { id: "c", startsAt: dia(16), seriesId: "daily" },
    { id: "y", startsAt: dia(20) },
  ]);
  assert.deepEqual(itens.map((i) => i.tipo), ["avulsa", "serie", "avulsa"]);
  const serie = itens[1];
  assert.equal(serie.proxima.id, "a");
  assert.deepEqual(serie.datas.map((d) => d.id), ["a", "b", "c"]);
  assert.equal(serie.frequencia, "Diária");
});
