import test from "node:test";
import assert from "node:assert/strict";
import { esperarToken } from "../lib/turnstile.ts";
import { corpoDaLista } from "../lib/waitlist.ts";

test("esperarToken: devolve o token assim que ele chega", async () => {
  let token = "";
  setTimeout(() => (token = "abc"), 30);
  assert.equal(await esperarToken(() => token, 1000, 5), "abc");
});

test("esperarToken: sem token no prazo, devolve vazio e não trava o envio", async () => {
  const inicio = Date.now();
  assert.equal(await esperarToken(() => "", 50, 5), "");
  assert.ok(Date.now() - inicio < 500);
});

test("corpoDaLista: manda o token só quando existe", () => {
  assert.deepEqual(corpoDaLista(" ana@exemplo.com ", { source: "direto" }, "tk"), { email: "ana@exemplo.com", source: "direto", turnstileToken: "tk" });
  assert.deepEqual(corpoDaLista("ana@exemplo.com", { source: "direto" }), { email: "ana@exemplo.com", source: "direto" });
  assert.deepEqual(corpoDaLista("ana@exemplo.com", { source: "direto" }, ""), { email: "ana@exemplo.com", source: "direto" });
});
