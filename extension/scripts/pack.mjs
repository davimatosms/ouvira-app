// Gera extension/ouvira-extensao-<versão>.zip a partir de dist/, com o manifest.json na raiz do zip,
// pronto para enviar na Chrome Web Store. Sem dependências: usa só node:zlib.
// Uso: npm run pack   (roda o build antes)
import { readFileSync, readdirSync, statSync, writeFileSync, existsSync } from "node:fs";
import { join, relative, sep } from "node:path";
import { deflateRawSync, crc32 as crc32Nativo } from "node:zlib";
import { fileURLToPath } from "node:url";
import { loadEnv } from "vite";
import { conferirPacote, mensagemDeErro } from "./conferir-pacote.mjs";

const raiz = fileURLToPath(new URL("..", import.meta.url));
const dist = join(raiz, "dist");

// Mesmas variáveis que o Vite usou no build: arquivos .env da pasta e o ambiente (#337).
const env = { ...loadEnv("production", raiz, "VITE_"), OUVIRA_PACK_DEMO: process.env.OUVIRA_PACK_DEMO };
const erros = conferirPacote(env);
if (erros.length) {
  console.error(mensagemDeErro(erros));
  process.exit(1);
}

if (!existsSync(join(dist, "manifest.json"))) {
  console.error("dist/manifest.json não existe. Rode npm run build antes.");
  process.exit(1);
}

const manifest = JSON.parse(readFileSync(join(dist, "manifest.json"), "utf8"));
const versao = manifest.version;
const pkg = JSON.parse(readFileSync(join(raiz, "package.json"), "utf8"));
if (pkg.version !== versao) {
  console.error(`Versões diferentes: package.json ${pkg.version} e manifest.json ${versao}. Acerte antes de empacotar.`);
  process.exit(1);
}

const TABELA = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[n] = c >>> 0;
  }
  return t;
})();
function crc32(buf) {
  if (typeof crc32Nativo === "function") return crc32Nativo(buf) >>> 0;
  let c = 0xffffffff;
  for (const b of buf) c = TABELA[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function listar(dir) {
  return readdirSync(dir)
    .sort()
    .flatMap((nome) => {
      const caminho = join(dir, nome);
      return statSync(caminho).isDirectory() ? listar(caminho) : [caminho];
    });
}

// Data fixa (1/1/2026) para o zip sair igual a cada build com os mesmos arquivos.
const HORA_DOS = 0;
const DATA_DOS = ((2026 - 1980) << 9) | (1 << 5) | 1;

const locais = [];
const central = [];
let deslocamento = 0;
for (const caminho of listar(dist)) {
  const nome = Buffer.from(relative(dist, caminho).split(sep).join("/"), "utf8");
  const dados = readFileSync(caminho);
  const comprimido = deflateRawSync(dados, { level: 9 });
  const usarDeflate = comprimido.length < dados.length;
  const corpo = usarDeflate ? comprimido : dados;
  const crc = crc32(dados);

  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0);
  local.writeUInt16LE(20, 4);
  local.writeUInt16LE(0x0800, 6); // nomes em UTF-8
  local.writeUInt16LE(usarDeflate ? 8 : 0, 8);
  local.writeUInt16LE(HORA_DOS, 10);
  local.writeUInt16LE(DATA_DOS, 12);
  local.writeUInt32LE(crc, 14);
  local.writeUInt32LE(corpo.length, 18);
  local.writeUInt32LE(dados.length, 22);
  local.writeUInt16LE(nome.length, 26);
  local.writeUInt16LE(0, 28);
  locais.push(local, nome, corpo);

  const cab = Buffer.alloc(46);
  cab.writeUInt32LE(0x02014b50, 0);
  cab.writeUInt16LE(20, 4);
  cab.writeUInt16LE(20, 6);
  cab.writeUInt16LE(0x0800, 8);
  cab.writeUInt16LE(usarDeflate ? 8 : 0, 10);
  cab.writeUInt16LE(HORA_DOS, 12);
  cab.writeUInt16LE(DATA_DOS, 14);
  cab.writeUInt32LE(crc, 16);
  cab.writeUInt32LE(corpo.length, 20);
  cab.writeUInt32LE(dados.length, 24);
  cab.writeUInt16LE(nome.length, 28);
  cab.writeUInt32LE(deslocamento, 42);
  central.push(cab, nome);

  deslocamento += local.length + nome.length + corpo.length;
}

const tamanhoCentral = central.reduce((s, b) => s + b.length, 0);
const fim = Buffer.alloc(22);
fim.writeUInt32LE(0x06054b50, 0);
fim.writeUInt16LE(central.length / 2, 8);
fim.writeUInt16LE(central.length / 2, 10);
fim.writeUInt32LE(tamanhoCentral, 12);
fim.writeUInt32LE(deslocamento, 16);

const saida = join(raiz, `ouvira-extensao-${versao}.zip`);
writeFileSync(saida, Buffer.concat([...locais, ...central, fim]));
console.log(`${relative(raiz, saida)}: ${central.length / 2} arquivos, ${Math.round(statSync(saida).size / 1024)} KB`);
