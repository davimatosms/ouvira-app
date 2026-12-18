// Confere que o manifest pede só o mínimo (issue #168). Roda no `npm run build`.
// Cada permissão precisa estar nesta lista, com o motivo e o uso no código que a justifica.
// Permissão nova: só depois de uma issue `precisa-do-davi` (regra de docs/agentes/README.md).
import { readFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const manifest = JSON.parse(readFileSync(join(root, "public/manifest.json"), "utf8"));
const src = readdirSync(join(root, "src"))
  .filter((f) => f.endsWith(".ts"))
  .map((f) => readFileSync(join(root, "src", f), "utf8"))
  .join("\n");

/** Permissão → uso no código que prova que ela é necessária. */
const PERMISSOES = {
  tabCapture: /chrome\.tabCapture\.getMediaStreamId/, // capturar o áudio da aba da reunião
  offscreen: /chrome\.offscreen\.createDocument/, // MediaRecorder roda no documento offscreen
  storage: /chrome\.storage\.local/, // login e estado da gravação
  activeTab: /chrome\.tabs\.query\(\{ active: true/, // ler o endereço e o título só da aba em que a pessoa clicou
  identity: /chrome\.identity\.launchWebAuthFlow/, // entrar com Google e verificação anti-robô
};

/** Sites onde a pílula "Ouvira gravando" aparece. Nada além das reuniões. */
const SITES_DA_PILULA = new Set([
  "https://meet.google.com/*",
  "https://teams.microsoft.com/*",
  "https://teams.live.com/*",
  "https://teams.cloud.microsoft/*", // endereço novo do Teams no navegador (#397)
  "https://app.zoom.us/*",
]);

const erros = [];
for (const p of manifest.permissions ?? []) {
  if (!(p in PERMISSOES)) erros.push(`permissão "${p}" não está na lista de permitidas`);
  else if (!PERMISSOES[p].test(src)) erros.push(`permissão "${p}" não é usada no código: remova do manifest`);
}
for (const campo of ["host_permissions", "optional_permissions", "optional_host_permissions"]) {
  if ((manifest[campo] ?? []).length) erros.push(`"${campo}" deve ficar vazio: a API fala com a extensão por CORS`);
}
for (const cs of manifest.content_scripts ?? []) {
  for (const m of cs.matches ?? []) if (!SITES_DA_PILULA.has(m)) erros.push(`content script em "${m}" fora dos sites de reunião`);
  if (cs.all_frames) erros.push("content script não deve rodar em todos os frames");
}
if (manifest.web_accessible_resources?.length) erros.push('"web_accessible_resources" deve ficar vazio');
if (manifest.externally_connectable) erros.push('"externally_connectable" não é usado');

if (erros.length) {
  console.error("manifest.json pede mais do que precisa:\n- " + erros.join("\n- "));
  process.exit(1);
}
console.log(`manifest ok: ${manifest.permissions.length} permissões, nenhum acesso a sites além das reuniões`);
