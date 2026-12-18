import { test } from "node:test";
import assert from "node:assert/strict";
import { HOJE_POUCO_MIN, horasEMinutos, htmlDoUso, textoHoje } from "../src/uso";
import { cotaRestanteMs, restamHoje } from "../src/types";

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

test("minutos de hoje: some quando a API não manda o teto do dia (#474)", () => {
  assert.equal(textoHoje({ minutesUsed: 10, minutesLimit: 300 }), "");
  assert.doesNotMatch(htmlDoUso({ minutesUsed: 10, minutesLimit: 300 }), /uso-hoje/);
  assert.equal(textoHoje({ minutesUsed: 10, minutesLimit: 300, minutesToday: 0, dailyLimit: 0 }), "");
});

test("minutos de hoje: mostra o que resta, com aviso abaixo de 15 min", () => {
  const u = { minutesUsed: 60, minutesLimit: 300, minutesToday: 48, dailyLimit: 90 };
  assert.equal(textoHoje(u), "Restam 42 minutos hoje.");
  assert.match(htmlDoUso(u), /<div class="hoje" id="uso-hoje">Restam 42 minutos hoje.<\/div>/);
  const pouco = { ...u, minutesToday: 89 };
  assert.equal(textoHoje(pouco), "Resta 1 minuto hoje. Uma gravação mais longa que isso vai ser recusada no envio.");
  assert.match(htmlDoUso(pouco), /class="hoje pouco"/);
  assert.equal(HOJE_POUCO_MIN, 15);
});

test("minutos de hoje: zerado ou passado do teto", () => {
  const u = { minutesUsed: 90, minutesLimit: 300, minutesToday: 95, dailyLimit: 90 };
  assert.equal(textoHoje(u), "Você já usou os minutos de hoje. Amanhã o limite do dia recomeça.");
  assert.equal(restamHoje(u), 0);
});

test("minutos de hoje aparecem também sem limite do mês", () => {
  assert.match(htmlDoUso({ minutesUsed: 75, minutesLimit: 0, minutesToday: 30, dailyLimit: 90 }), /Restam 60 minutos hoje/);
});

test("aviso da pílula usa o menor entre o que resta do mês e de hoje", () => {
  assert.equal(cotaRestanteMs({ minutesUsed: 100, minutesLimit: 300 }), 200 * 60_000);
  assert.equal(cotaRestanteMs({ minutesUsed: 100, minutesLimit: 300, minutesToday: 80, dailyLimit: 90 }), 10 * 60_000);
  assert.equal(cotaRestanteMs({ minutesUsed: 295, minutesLimit: 300, minutesToday: 0, dailyLimit: 90 }), 5 * 60_000);
  assert.equal(cotaRestanteMs({ minutesUsed: 10, minutesLimit: 0, minutesToday: 30, dailyLimit: 90 }), 60 * 60_000);
  assert.equal(cotaRestanteMs({ minutesUsed: 10, minutesLimit: 0 }), undefined);
});
