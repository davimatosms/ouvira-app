import { test } from "node:test";
import assert from "node:assert/strict";
import { atalhoDeBusca, rotuloAtalho } from "../lib/atalhos.ts";

const t = (key, extra = {}) => ({ key, ctrlKey: false, metaKey: false, altKey: false, shiftKey: false, ...extra });

test("Ctrl+K e Cmd+K focam a busca, até dentro de um campo", () => {
  assert.equal(atalhoDeBusca(t("k", { ctrlKey: true }), false, false), true);
  assert.equal(atalhoDeBusca(t("K", { metaKey: true }), true, false), true);
  assert.equal(atalhoDeBusca(t("k", { ctrlKey: true, shiftKey: true }), false, false), false);
  assert.equal(atalhoDeBusca(t("k"), false, false), false);
});

test("/ foca a busca só fora de campos de texto", () => {
  assert.equal(atalhoDeBusca(t("/"), false, false), true);
  assert.equal(atalhoDeBusca(t("/"), true, false), false);
  assert.equal(atalhoDeBusca(t("/", { ctrlKey: true }), false, false), false);
  assert.equal(atalhoDeBusca(t("/", { altKey: true }), false, false), false);
});

test("com uma janela aberta, nenhum atalho age", () => {
  assert.equal(atalhoDeBusca(t("/"), false, true), false);
  assert.equal(atalhoDeBusca(t("k", { metaKey: true }), false, true), false);
});

test("rótulo do atalho segue o sistema", () => {
  assert.equal(rotuloAtalho("MacIntel"), "⌘K");
  assert.equal(rotuloAtalho("iPhone"), "⌘K");
  assert.equal(rotuloAtalho("Win32"), "Ctrl K");
  assert.equal(rotuloAtalho("Linux x86_64"), "Ctrl K");
  assert.equal(rotuloAtalho(""), "Ctrl K");
});
