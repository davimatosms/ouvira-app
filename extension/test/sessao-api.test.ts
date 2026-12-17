// #169: o que a extensão faz quando o login expira (401) ou a API não responde.
// chrome.storage e fetch são falsos; a API aponta para http://api.teste (scripts/test.mjs).
import { test, beforeEach } from "node:test";
import assert from "node:assert/strict";

const store: Record<string, unknown> = {};
(globalThis as unknown as { chrome: unknown }).chrome = {
  storage: {
    local: {
      get: async (k: string) => (k in store ? { [k]: store[k] } : {}),
      set: async (o: Record<string, unknown>) => { Object.assign(store, o); },
      remove: async (k: string) => { delete store[k]; },
    },
  },
};

const api = await import("../src/api");

let resposta: () => Promise<Response>;
globalThis.fetch = (async () => resposta()) as typeof fetch;
const json = (status: number, body: unknown) => async () => new Response(JSON.stringify(body), { status });

beforeEach(() => {
  for (const k of Object.keys(store)) delete store[k];
  store.auth = { token: "token-velho", user: { id: "1", name: "Ana", email: "ana@x.com", avatarUrl: null } };
});

test("token inválido (401): sai da conta, marca a sessão como expirada e explica", async () => {
  resposta = json(401, { message: "Não autenticado." });
  await assert.rejects(api.getUsage(), { message: "Sua sessão expirou. Entre de novo." });
  assert.equal(store.auth, undefined);
  assert.equal(store.sessaoExpirada, true);
});

test("entrar de novo apaga o aviso de sessão expirada", async () => {
  store.sessaoExpirada = true;
  await api.saveAuth({ token: "novo", user: { id: "1", name: null, email: "ana@x.com", avatarUrl: null } });
  assert.equal(store.sessaoExpirada, undefined);
});

test("sair pelo avatar não mostra 'sessão expirou' depois", async () => {
  resposta = json(401, {});
  await api.logout();
  assert.equal(store.auth, undefined);
  assert.equal(store.sessaoExpirada, undefined);
});

test("código errado no login (401 sem token) não vira 'sessão expirada'", async () => {
  delete store.auth;
  resposta = json(401, { message: "Código inválido ou expirado." });
  await assert.rejects(api.verifyEmailCode("ana@x.com", "000000"), { message: "Código inválido ou expirado." });
  assert.equal(store.sessaoExpirada, undefined);
});

test("API fora (sem resposta): mensagem de API fora, login continua", async () => {
  resposta = async () => { throw new TypeError("Failed to fetch"); };
  await assert.rejects(api.getUsage(), { message: "Não conseguimos falar com a Ouvira agora. Tente de novo em instantes." });
  assert.ok(store.auth);
});

test("API fora (502 do proxy): mesma mensagem, login continua", async () => {
  resposta = async () => new Response("<html>Bad Gateway</html>", { status: 502 });
  await assert.rejects(api.getUsage(), { message: "Não conseguimos falar com a Ouvira agora. Tente de novo em instantes." });
  assert.ok(store.auth);
});

test("outros erros seguem com a mensagem da API", async () => {
  resposta = json(429, { message: "Muitas tentativas." });
  await assert.rejects(api.getUsage(), { message: "Muitas tentativas." });
  assert.ok(store.auth);
});
