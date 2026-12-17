import { test } from "node:test";
import assert from "node:assert/strict";
import { googleConfigurado, mostrarGoogle } from "../src/config";

const REAL = "123456789-abc.apps.googleusercontent.com";

test("placeholder ou vazio: Google não configurado", () => {
  assert.equal(googleConfigurado("SEU_CLIENT_ID.apps.googleusercontent.com"), false);
  assert.equal(googleConfigurado(""), false);
  assert.equal(googleConfigurado("   "), false);
  assert.equal(googleConfigurado(REAL), true);
});

test("o botão aparece no demo ou com o client id real", () => {
  assert.equal(mostrarGoogle(true, "SEU_CLIENT_ID.apps.googleusercontent.com"), true);
  assert.equal(mostrarGoogle(false, REAL), true);
  assert.equal(mostrarGoogle(false, "SEU_CLIENT_ID.apps.googleusercontent.com"), false);
  assert.equal(mostrarGoogle(false, ""), false);
});
