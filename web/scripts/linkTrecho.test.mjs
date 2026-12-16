import { test } from "node:test";
import assert from "node:assert/strict";
import { linkTrecho } from "../lib/linkTrecho.ts";

test("abre a reunião no início da fala", () => {
  assert.equal(linkTrecho("https://ouvira.matosstudio.tech", "8f1c-uuid", 135), "https://ouvira.matosstudio.tech/app/reuniao/?id=8f1c-uuid&t=135");
});

test("segundos quebrados vão para baixo e nunca ficam negativos", () => {
  assert.equal(linkTrecho("https://x.app", "a", 42.9), "https://x.app/app/reuniao/?id=a&t=42");
  assert.equal(linkTrecho("https://x.app", "a", -3), "https://x.app/app/reuniao/?id=a&t=0");
  assert.equal(linkTrecho("https://x.app", "a", Number.NaN), "https://x.app/app/reuniao/?id=a&t=0");
});

test("barra no fim da origem não duplica e o id é codificado", () => {
  assert.equal(linkTrecho("https://x.app/", "a b&c", 7), "https://x.app/app/reuniao/?id=a%20b%26c&t=7");
});
