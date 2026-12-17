// Todo site do content script precisa ser reconhecido como reunião (#397): pelo popup (detectPlatform)
// e pela pílula (plataformaDaPagina). Um site no manifest que o código não conhece mostra a pílula errada.
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { detectPlatform } from "../src/util";
import { plataformaDaPagina } from "../src/pilula-posicao";

// npm test roda dentro de extension/.
const manifest = JSON.parse(readFileSync(join(process.cwd(), "public", "manifest.json"), "utf8"));
const sites: string[] = manifest.content_scripts.flatMap((cs: { matches: string[] }) => cs.matches);

test("o Teams no endereço novo está no content script", () => {
  assert.ok(sites.includes("https://teams.cloud.microsoft/*"));
});

test("todo site do content script é uma reunião conhecida", () => {
  for (const m of sites) {
    const url = m.replace("/*", "/reuniao");
    const host = new URL(url).host;
    assert.ok(detectPlatform(url).ok, `popup não reconhece ${host}`);
    assert.ok(["meet", "teams", "zoom"].includes(plataformaDaPagina(host)), `pílula não reconhece ${host}`);
  }
});
