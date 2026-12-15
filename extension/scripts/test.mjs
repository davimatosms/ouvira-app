// Roda os testes da extensão: empacota cada test/*.test.ts com o esbuild (que já vem com o Vite)
// e passa para o node --test. Sem dependência nova. As variáveis do Vite viram valores fixos de teste.
import { build } from "esbuild";
import { readdirSync, mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { spawnSync } from "node:child_process";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const testes = readdirSync(join(root, "test")).filter((f) => f.endsWith(".test.ts"));
const out = mkdtempSync(join(tmpdir(), "ouvira-ext-test-"));
await build({
  entryPoints: testes.map((f) => join(root, "test", f)),
  outdir: out, bundle: true, platform: "node", format: "esm", target: "node20",
  outExtension: { ".js": ".mjs" }, logLevel: "warning",
  define: { "import.meta.env": JSON.stringify({ VITE_OUVIRA_API_URL: "http://api.teste", VITE_OUVIRA_APP_URL: "http://app.teste" }) },
});
const r = spawnSync(process.execPath, ["--test", ...testes.map((f) => join(out, f.replace(/\.ts$/, ".mjs")))], { stdio: "inherit" });
process.exit(r.status ?? 1);
