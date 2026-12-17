import { test } from "node:test";
import assert from "node:assert/strict";
import { faseDoLogin, PEDIDO_MS } from "../src/login-pendente";
import { LOGIN_PENDENTE_MS } from "../src/types";

const agora = 1_000_000_000;

test("sem login pendente: nada", () => {
  assert.equal(faseDoLogin(undefined, agora), "nada");
});

test("pedido em andamento segura o botão por até 2 min", () => {
  assert.equal(faseDoLogin({ email: "a@b.com", sentAt: 0, pedidoEm: agora - 5_000 }, agora), "pedindo");
  assert.equal(faseDoLogin({ email: "a@b.com", sentAt: 0, pedidoEm: agora - PEDIDO_MS }, agora), "nada");
  assert.equal(faseDoLogin({ email: "a@b.com", sentAt: 0 }, agora), "nada"); // versão antiga, sem pedidoEm
});

test("código enviado: tela do código enquanto ele vale", () => {
  assert.equal(faseDoLogin({ email: "a@b.com", sentAt: agora - 60_000 }, agora), "codigo");
  assert.equal(faseDoLogin({ email: "a@b.com", sentAt: agora - LOGIN_PENDENTE_MS }, agora), "nada");
});

test("pedido que falhou mostra o erro, mesmo sem horário", () => {
  assert.equal(faseDoLogin({ email: "a@b.com", sentAt: 0, erro: "Verificação recusada." }, agora), "falhou");
});
