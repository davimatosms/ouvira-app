import { test } from "node:test";
import assert from "node:assert/strict";
import { horasEMinutos, htmlDoUso } from "../src/uso";

test("sem o uso da API, o bloco não aparece (#401)", () => {
  assert.equal(htmlDoUso(null), "");
  assert.doesNotMatch(htmlDoUso(null), /10h/);
});

test("com o uso, mostra o usado, o limite do plano e a barra", () => {
  const h = htmlDoUso({ minutesUsed: 192, minutesLimit: 300 });
  assert.match(h, /Uso do mês · 3h 12min de 5h 00min/);
  assert.match(h, /width:64%/);
});

test("a barra para em 100% quando passa do limite", () => {
  assert.match(htmlDoUso({ minutesUsed: 400, minutesLimit: 300 }), /width:100%/);
});

test("limite 0 é sem limite: só o usado, sem barra", () => {
  const h = htmlDoUso({ minutesUsed: 75, minutesLimit: 0 });
  assert.match(h, /Uso do mês · 1h 15min</);
  assert.doesNotMatch(h, /class="bar"/);
  assert.doesNotMatch(h, /NaN|Infinity/);
});

test("horasEMinutos", () => {
  assert.equal(horasEMinutos(0), "0h 00min");
  assert.equal(horasEMinutos(605), "10h 05min");
});
