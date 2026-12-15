// Content-Security-Policy do site (issue #164), aplicada depois do `next build`.
//
// O site é export estático (servido pelo Nginx da VPS, depois Cloudflare Pages), então o `headers()` do
// next.config não vale. Este script percorre `out/**/*.html`, calcula o SHA-256 de cada <script> inline que
// executa (os do Next/React e o da classe `js`) e põe uma <meta http-equiv="Content-Security-Policy"> logo
// depois do <meta charSet>, antes de qualquer script. Assim o script-src fica sem 'unsafe-inline' e sem 'unsafe-eval'.
//
// A meta não aceita frame-ancestors nem Report-Only: o bloqueio de iframe vem do X-Frame-Options: DENY do Nginx.
// Origens externas liberadas: Google login (GIS), Turnstile, a API (NEXT_PUBLIC_API_URL) e o Umami, se houver.
// Rodar à mão: `node scripts/csp.mjs [pasta]` (padrão: out).
import { createHash } from "node:crypto";
import { readFileSync, readdirSync, statSync, writeFileSync } from "node:fs";
import { join } from "node:path";

const OUT = process.argv[2] ?? "out";
const GOOGLE = "https://accounts.google.com";
const TURNSTILE = "https://challenges.cloudflare.com";

/** Origem (esquema + host + porta) de uma URL do ambiente, ou null se vazia ou inválida. */
export function originOf(url) {
  if (!url) return null;
  try {
    return new URL(url).origin;
  } catch {
    return null;
  }
}

/** <script> inline que o navegador executa: sem src e sem type, ou type JavaScript/module. JSON-LD não executa. */
const SCRIPT_RE = /<script\b([^>]*)>([\s\S]*?)<\/script>/gi;
function executes(attrs) {
  if (/\ssrc\s*=/i.test(attrs)) return false;
  const type = /\stype\s*=\s*"([^"]*)"/i.exec(attrs)?.[1]?.trim().toLowerCase();
  return !type || type === "module" || type === "text/javascript" || type === "application/javascript";
}

/** Hashes ('sha256-...') dos scripts inline executáveis do HTML, sem repetir. */
export function inlineHashes(html) {
  const out = new Set();
  for (const [, attrs, body] of html.matchAll(SCRIPT_RE)) {
    if (executes(attrs)) out.add(`'sha256-${createHash("sha256").update(body, "utf8").digest("base64")}'`);
  }
  return [...out];
}

/** Monta a política. `hashes` entra no script-src; `api` e `umami` são origens (ou null). */
export function policy({ hashes, api, umami }) {
  const extra = (...xs) => xs.filter(Boolean);
  const dirs = {
    "default-src": ["'self'"],
    "script-src": ["'self'", ...hashes, `${GOOGLE}/gsi/`, TURNSTILE, ...extra(umami)],
    "style-src": ["'self'", "'unsafe-inline'", `${GOOGLE}/gsi/style`],
    "img-src": ["'self'", "data:", "blob:", "https:"],
    "font-src": ["'self'", "data:"],
    "connect-src": ["'self'", ...extra(api, umami), `${GOOGLE}/gsi/`],
    "media-src": ["'self'", "blob:", ...extra(api)],
    "frame-src": [GOOGLE, TURNSTILE],
    "worker-src": ["'self'", "blob:"],
    "manifest-src": ["'self'"],
    "object-src": ["'none'"],
    "base-uri": ["'self'"],
    "form-action": ["'self'"],
  };
  return Object.entries(dirs).map(([k, v]) => `${k} ${v.join(" ")}`).join("; ") + "; upgrade-insecure-requests";
}

const CHARSET_RE = /<meta\s+charset\s*=\s*"?utf-8"?\s*\/?>/i;

/**
 * Põe (ou troca) a meta CSP logo depois do <meta charSet="utf-8"> (ou do <head>, se não houver charset).
 * O charset precisa ficar nos primeiros 1024 bytes: o Nginx não manda charset no Content-Type, e lido em outra
 * codificação o texto dos scripts muda e o hash deixa de bater. Lança erro se o HTML não tiver <head>.
 */
export function withCsp(html, csp) {
  const clean = html.replace(/<meta http-equiv="Content-Security-Policy"[^>]*>/i, "");
  const head = /<head\b[^>]*>/i.exec(clean);
  if (!head) throw new Error("HTML sem <head>");
  const charset = CHARSET_RE.exec(clean);
  const at = charset && charset.index > head.index ? charset.index + charset[0].length : head.index + head[0].length;
  const attr = csp.replace(/&/g, "&amp;").replace(/"/g, "&quot;");
  return `${clean.slice(0, at)}<meta http-equiv="Content-Security-Policy" content="${attr}"/>${clean.slice(at)}`;
}

/**
 * Confere o HTML final: o charset fica nos primeiros 1024 bytes, a meta CSP vem antes do primeiro <script> e cobre
 * todo script inline executável.
 */
export function check(html) {
  const meta = html.indexOf('<meta http-equiv="Content-Security-Policy"');
  const firstScript = html.search(/<script\b/i);
  if (meta < 0) return "sem a meta CSP";
  const charset = CHARSET_RE.exec(html);
  if (!charset) return "sem <meta charSet=\"utf-8\">";
  if (Buffer.byteLength(html.slice(0, charset.index + charset[0].length), "utf8") > 1024) {
    return "o <meta charSet> passou dos primeiros 1024 bytes";
  }
  if (firstScript >= 0 && firstScript < meta) return "há <script> antes da meta CSP";
  const content = /<meta http-equiv="Content-Security-Policy" content="([^"]*)"/i.exec(html)[1];
  const missing = inlineHashes(html).filter((h) => !content.includes(h));
  if (missing.length) return `${missing.length} script(s) inline sem hash`;
  if (/<[a-z][^>]*\son[a-z]+\s*=\s*"/i.test(html)) return "há atributo de evento inline (onclick=...)";
  return null;
}

function htmlFiles(dir) {
  return readdirSync(dir).flatMap((name) => {
    const p = join(dir, name);
    return statSync(p).isDirectory() ? htmlFiles(p) : p.endsWith(".html") ? [p] : [];
  });
}

function main() {
  const api = originOf(process.env.NEXT_PUBLIC_API_URL);
  const umami = process.env.NEXT_PUBLIC_UMAMI_SRC && process.env.NEXT_PUBLIC_UMAMI_WEBSITE_ID
    ? originOf(process.env.NEXT_PUBLIC_UMAMI_SRC) : null;
  const files = htmlFiles(OUT);
  const problems = [];
  for (const f of files) {
    const html = readFileSync(f, "utf8");
    const done = withCsp(html, policy({ hashes: inlineHashes(html), api, umami }));
    const err = check(done);
    if (err) problems.push(`${f}: ${err}`);
    writeFileSync(f, done);
  }
  if (problems.length) {
    console.error(`[csp] ${problems.length} página(s) com problema:\n${problems.join("\n")}`);
    process.exit(1);
  }
  console.log(`[csp] CSP aplicada em ${files.length} página(s). API: ${api ?? "nenhuma (modo demo)"}; Umami: ${umami ?? "não"}.`);
}

if (import.meta.url === `file://${process.argv[1]}`) main();
