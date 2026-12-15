// Testes do scripts/csp.mjs (CSP do site, issue #164). Rodar: npm test
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { test } from "node:test";
import { check, inlineHashes, originOf, policy, withCsp } from "./csp.mjs";

const sha = (s) => `'sha256-${createHash("sha256").update(s, "utf8").digest("base64")}'`;
const PAGE = `<!DOCTYPE html><html><head><meta charSet="utf-8"/><script>document.documentElement.classList.add('js')</script>`
  + `<script src="/_next/static/chunks/a.js" async=""></script><script type="application/ld+json">{"a":1}</script>`
  + `</head><body><script id="_R_">self.__next_f=[]</script><script>self.__next_f.push([1,"x"])</script></body></html>`;

test("hash só dos scripts inline que executam (sem src e sem JSON-LD)", () => {
  assert.deepEqual(inlineHashes(PAGE).sort(), [
    sha("document.documentElement.classList.add('js')"),
    sha("self.__next_f=[]"),
    sha('self.__next_f.push([1,"x"])'),
  ].sort());
});

test("política sem unsafe-eval e sem unsafe-inline no script-src", () => {
  const p = policy({ hashes: [sha("x")], api: "https://api.ouvira.app", umami: null });
  const script = p.split("; ").find((d) => d.startsWith("script-src "));
  assert.ok(!p.includes("unsafe-eval"));
  assert.ok(!script.includes("unsafe-inline"));
  assert.ok(script.includes(sha("x")));
  assert.match(p, /connect-src 'self' https:\/\/api\.ouvira\.app /);
  assert.match(p, /object-src 'none'/);
  assert.match(p, /frame-src https:\/\/accounts\.google\.com https:\/\/challenges\.cloudflare\.com/);
});

test("Umami entra no script-src e no connect-src só quando configurado", () => {
  const sem = policy({ hashes: [], api: null, umami: null });
  const com = policy({ hashes: [], api: null, umami: "https://umami.exemplo.com" });
  assert.ok(!sem.includes("umami"));
  assert.match(com, /script-src [^;]*https:\/\/umami\.exemplo\.com/);
  assert.match(com, /connect-src [^;]*https:\/\/umami\.exemplo\.com/);
});

test("meta vai logo depois do <meta charSet>, antes de qualquer script, e passa na checagem", () => {
  const out = withCsp(PAGE, policy({ hashes: inlineHashes(PAGE), api: null, umami: null }));
  assert.ok(out.includes('<meta charSet="utf-8"/><meta http-equiv="Content-Security-Policy"'));
  assert.ok(out.indexOf("Content-Security-Policy") < out.indexOf("<script"));
  assert.equal(check(out), null);
  // Rodar de novo troca a meta em vez de duplicar.
  const again = withCsp(out, "default-src 'self'");
  assert.equal(again.split("Content-Security-Policy").length, 2);
});

test("checagem acusa script sem hash e atributo de evento inline", () => {
  const semHash = withCsp(PAGE, policy({ hashes: [], api: null, umami: null }));
  assert.match(check(semHash), /sem hash/);
  const evento = withCsp(PAGE.replace("<body>", '<body><img src="x" onerror="alert(1)">'), policy({ hashes: inlineHashes(PAGE), api: null, umami: null }));
  assert.match(check(evento), /evento inline/);
});

test("originOf ignora vazio e URL inválida e corta o caminho", () => {
  assert.equal(originOf(""), null);
  assert.equal(originOf(undefined), null);
  assert.equal(originOf("não é url"), null);
  assert.equal(originOf("https://api.ouvira.app/api/"), "https://api.ouvira.app");
});

test("charset continua nos primeiros 1024 bytes mesmo com política grande", () => {
  // Simula o Next: vários <link> entre o charset e o primeiro script, e uma política com muitos hashes.
  const links = '<link rel="preload" href="/_next/static/media/x.woff2" as="font"/>'.repeat(20);
  const page = PAGE.replace('<meta charSet="utf-8"/>', `<meta charSet="utf-8"/>${links}`);
  const hashes = Array.from({ length: 40 }, (_, i) => sha(`s${i}`));
  const out = withCsp(page, policy({ hashes: [...hashes, ...inlineHashes(page)], api: "https://api.ouvira.app", umami: "https://umami.exemplo.com" }));
  assert.ok(out.indexOf('<meta charSet="utf-8"/>') < 100);
  assert.equal(check(out), null);
});

test("checagem acusa charset depois dos 1024 bytes", () => {
  const page = PAGE.replace('<meta charSet="utf-8"/>', `<title>${"x".repeat(1100)}</title><meta charSet="utf-8"/>`);
  const out = withCsp(page, policy({ hashes: inlineHashes(page), api: null, umami: null }));
  assert.match(check(out), /1024 bytes/);
});
