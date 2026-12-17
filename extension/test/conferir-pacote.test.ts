import { test } from "node:test";
import assert from "node:assert/strict";
import { conferirPacote, mensagemDeErro } from "../scripts/conferir-pacote.mjs";

const ok = { VITE_OUVIRA_API_URL: "https://api.ouvira.app", VITE_OUVIRA_APP_URL: "https://ouvira.app" };

test("com as duas URLs em https, pode empacotar", () => {
  assert.deepEqual(conferirPacote(ok), []);
});

test("sem a URL da API (modo demo), não empacota", () => {
  const erros = conferirPacote({ VITE_OUVIRA_APP_URL: "https://ouvira.app" });
  assert.equal(erros.length, 1);
  assert.match(erros[0], /VITE_OUVIRA_API_URL não está definida/);
});

test("vazio ou só espaços conta como não definida", () => {
  assert.equal(conferirPacote({ ...ok, VITE_OUVIRA_APP_URL: "  " }).length, 1);
  assert.equal(conferirPacote({}).length, 2);
});

test("http e localhost não servem para o pacote da loja", () => {
  assert.match(conferirPacote({ ...ok, VITE_OUVIRA_APP_URL: "http://localhost:3000" })[0], /https/);
  assert.match(conferirPacote({ ...ok, VITE_OUVIRA_API_URL: "https://localhost:8080" })[0], /máquina local/);
  assert.match(conferirPacote({ ...ok, VITE_OUVIRA_API_URL: "https://127.0.0.1" })[0], /máquina local/);
  assert.deepEqual(conferirPacote({ ...ok, VITE_OUVIRA_API_URL: "https://localhost.ouvira.app" }), []);
});

test("OUVIRA_PACK_DEMO=1 empacota o demo de propósito", () => {
  assert.deepEqual(conferirPacote({ OUVIRA_PACK_DEMO: "1" }), []);
  assert.equal(conferirPacote({ OUVIRA_PACK_DEMO: "sim" }).length, 2);
});

test("a mensagem diz o que falta e o comando certo", () => {
  const m = mensagemDeErro(conferirPacote({}));
  assert.match(m, /modo demo/);
  assert.match(m, /- VITE_OUVIRA_API_URL/);
  assert.match(m, /npm run pack/);
});
