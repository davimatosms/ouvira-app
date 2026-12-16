// #230: renovação do token de 7 dias. Decisão pura e o fluxo com chrome.storage e fetch falsos.
import { test, beforeEach } from "node:test";
import assert from "node:assert/strict";
import { precisaRenovar, vencimentoDoToken } from "../src/sessao";

const b64url = (o: unknown) => Buffer.from(JSON.stringify(o)).toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const jwt = (payload: object) => `${b64url({ alg: "HS256" })}.${b64url(payload)}.assinatura`;
const DIA = 24 * 3600 * 1000;
const agora = Date.UTC(2026, 11, 16, 12);
const vence = (ms: number) => jwt({ sub: "1", exp: Math.floor((agora + ms) / 1000) });

test("decisão: renova perto de vencer, não longe, não vencido, não token inválido", () => {
  assert.equal(precisaRenovar(vence(2 * DIA), agora), true);
  assert.equal(precisaRenovar(vence(5 * 60 * 1000), agora), true);
  assert.equal(precisaRenovar(vence(6 * DIA), agora), false);
  assert.equal(precisaRenovar(vence(-60 * 1000), agora), false);
  assert.equal(precisaRenovar("demo-token", agora), false);
  assert.equal(precisaRenovar("a.%%%.c", agora), false);
  assert.equal(precisaRenovar(jwt({ sub: "1" }), agora), false);
  assert.equal(precisaRenovar(null, agora), false);
});

test("lê o exp em base64url", () => {
  assert.equal(vencimentoDoToken(jwt({ sub: "ção?>", exp: 1800000000 })), 1800000000000);
});

// ---- fluxo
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
const user = { id: "1", name: "Ana", email: "ana@x.com", avatarUrl: null };
let chamadas: string[] = [];
let resposta: () => Promise<Response>;
globalThis.fetch = (async (url: string, init?: RequestInit) => {
  chamadas.push(`${init?.method} ${String(url).replace("http://api.teste", "")}`);
  return resposta();
}) as typeof fetch;

beforeEach(() => {
  for (const k of Object.keys(store)) delete store[k];
  chamadas = [];
});

test("token perto de vencer é trocado e guardado", async () => {
  store.auth = { token: vence(DIA), user };
  const novo = vence(7 * DIA);
  resposta = async () => new Response(JSON.stringify({ token: novo, user }), { status: 200 });
  await api.renovarSessao(agora);
  assert.deepEqual(chamadas, ["POST /api/auth/refresh"]);
  assert.equal((store.auth as { token: string }).token, novo);
});

test("token longe de vencer não chama a API", async () => {
  store.auth = { token: vence(6 * DIA), user };
  await api.renovarSessao(agora);
  assert.deepEqual(chamadas, []);
});

test("chamadas juntas fazem um pedido só", async () => {
  store.auth = { token: vence(DIA), user };
  resposta = async () => new Response(JSON.stringify({ token: vence(7 * DIA), user }), { status: 200 });
  await Promise.all([api.renovarSessao(agora), api.renovarSessao(agora), api.renovarSessao(agora)]);
  assert.equal(chamadas.length, 1);
});

test("401 na renovação vira o aviso de sessão expirada", async () => {
  store.auth = { token: vence(DIA), user };
  resposta = async () => new Response(JSON.stringify({ message: "Não autenticado." }), { status: 401 });
  await api.renovarSessao(agora);
  assert.equal(store.auth, undefined);
  assert.equal(store.sessaoExpirada, true);
});

test("API fora: mantém o token atual e não rejeita", async () => {
  const atual = vence(DIA);
  store.auth = { token: atual, user };
  resposta = async () => { throw new TypeError("Failed to fetch"); };
  await api.renovarSessao(agora);
  assert.equal((store.auth as { token: string }).token, atual);
  assert.equal(store.sessaoExpirada, undefined);
});
