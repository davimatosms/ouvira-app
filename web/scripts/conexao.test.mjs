import { test } from "node:test";
import assert from "node:assert/strict";
import { criarConexao, proximoEstado } from "../lib/conexao.ts";

test("offline e falha de rede deixam o app sem conexão", () => {
  assert.deepEqual(proximoEstado({ semConexao: false }, "offline"), { estado: { semConexao: true }, recarregar: false });
  assert.deepEqual(proximoEstado({ semConexao: false }, "falha-rede"), { estado: { semConexao: true }, recarregar: false });
});

test("a volta (online ou resposta do servidor) recarrega só quando estava sem conexão", () => {
  assert.deepEqual(proximoEstado({ semConexao: true }, "online"), { estado: { semConexao: false }, recarregar: true });
  assert.deepEqual(proximoEstado({ semConexao: true }, "sucesso"), { estado: { semConexao: false }, recarregar: true });
  assert.deepEqual(proximoEstado({ semConexao: false }, "sucesso"), { estado: { semConexao: false }, recarregar: false });
});

test("quem assina ouve só as mudanças, e a volta pede recarga uma vez", () => {
  const c = criarConexao();
  const ouvido = [];
  const sair = c.assinar((e, r) => ouvido.push([e.semConexao, r]));
  c.notificar("sucesso");
  c.notificar("falha-rede");
  c.notificar("falha-rede");
  c.notificar("offline");
  c.notificar("sucesso");
  c.notificar("sucesso");
  assert.deepEqual(ouvido, [[true, false], [false, true]]);
  sair();
  c.notificar("offline");
  assert.equal(ouvido.length, 2);
  assert.equal(c.atual().semConexao, true);
});
