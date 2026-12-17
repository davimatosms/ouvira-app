import { test } from "node:test";
import assert from "node:assert/strict";
import { linksLegais, rodapeEntrar } from "../src/legal";

test("as páginas legais ficam no app, com a barra do export estático", () => {
  assert.deepEqual(linksLegais("https://ouvira.app"), {
    termos: "https://ouvira.app/termos/",
    privacidade: "https://ouvira.app/privacidade/",
  });
});

test("appUrl com ou sem barra no fim dá o mesmo endereço", () => {
  assert.deepEqual(linksLegais("https://ouvira.app/"), linksLegais("https://ouvira.app"));
  assert.deepEqual(linksLegais(" https://ouvira.app// "), linksLegais("https://ouvira.app"));
});

test("o rodapé abre os dois textos numa aba nova", () => {
  const html = rodapeEntrar("https://ouvira.app");
  assert.match(html, /^Ao entrar, você aceita os <a /);
  assert.match(html, /href="https:\/\/ouvira\.app\/termos\/" target="_blank" rel="noopener">Termos de uso<\/a>/);
  assert.match(html, /href="https:\/\/ouvira\.app\/privacidade\/" target="_blank" rel="noopener">Política de privacidade<\/a>\.$/);
});

test("o endereço vai escapado no atributo", () => {
  assert.doesNotMatch(rodapeEntrar('https://x.app/"><script>'), /<script>/);
});
