import { test } from "node:test";
import assert from "node:assert/strict";
import { tituloAba } from "../lib/tituloAba.ts";

test("nome da tela ou da reunião seguido de Ouvira", () => {
  assert.equal(tituloAba("Tarefas"), "Tarefas · Ouvira");
  assert.equal(tituloAba("Planejamento Q1"), "Planejamento Q1 · Ouvira");
});

test("espaços e quebras de linha do título viram um espaço só", () => {
  assert.equal(tituloAba("  Daily\n  do   time "), "Daily do time · Ouvira");
});

test("sem nome usa o reserva", () => {
  assert.equal(tituloAba("", "Reunião"), "Reunião · Ouvira");
  assert.equal(tituloAba("   ", "Reunião"), "Reunião · Ouvira");
  assert.equal(tituloAba(null, "Reunião"), "Reunião · Ouvira");
  assert.equal(tituloAba(undefined, "Reunião"), "Reunião · Ouvira");
});

test("sem nome e sem reserva fica só Ouvira", () => {
  assert.equal(tituloAba(""), "Ouvira");
  assert.equal(tituloAba(null, "  "), "Ouvira");
});
