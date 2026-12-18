// Confere a ficha da Chrome Web Store (docs/extensao-chrome-web-store.md) contra o manifest (#475):
// toda permissão e todo site de content script precisa de justificativa, e o resumo cabe no limite da loja.
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { join } from "node:path";

// npm test roda dentro de extension/.
const doc = readFileSync(join(process.cwd(), "..", "docs", "extensao-chrome-web-store.md"), "utf8");
const manifest = JSON.parse(readFileSync(join(process.cwd(), "public", "manifest.json"), "utf8"));

function secao(titulo: string): string {
  const i = doc.indexOf(titulo);
  assert.ok(i >= 0, `seção "${titulo}" não encontrada`);
  const fim = doc.indexOf("\n## ", i + 1);
  return doc.slice(i, fim < 0 ? undefined : fim);
}

test("toda permissão do manifest tem justificativa na ficha", () => {
  const perm = secao("## 4. Permissões");
  for (const p of manifest.permissions as string[]) {
    assert.match(perm, new RegExp("\\| `" + p + "` \\|"), `falta justificar ${p}`);
  }
});

test("todo site de content script aparece na justificativa", () => {
  const perm = secao("## 4. Permissões");
  for (const cs of manifest.content_scripts as { matches: string[] }[]) {
    for (const m of cs.matches) {
      const host = new URL(m.replace("*", "x")).host;
      assert.ok(perm.includes("`" + host + "`"), `falta o site ${host}`);
    }
  }
});

test("o resumo da loja tem até 132 caracteres", () => {
  const m = secao("## 2. Ficha").match(/\*\*Resumo[^\n]*\n\n> ([^\n]+)/);
  assert.ok(m, "resumo não encontrado");
  assert.ok([...m[1]].length <= 132, `resumo com ${[...m[1]].length} caracteres`);
});

test("a ficha usa o mesmo prazo do áudio que os planos", () => {
  const ficha = secao("## 2. Ficha");
  assert.match(ficha, /7 dias no plano Grátis/);
  assert.match(ficha, /1 ano nos planos pagos/);
});
