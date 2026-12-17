import { test } from "node:test";
import assert from "node:assert/strict";
import { msgOutraConta, outraConta } from "../src/dono";

const auth = (email: string) => ({ user: { id: "1", name: null, email, avatarUrl: null } });

test("#432: a mesma conta logada pode reenviar", () => {
  assert.equal(outraConta({ conta: "ana@empresa.com" }, auth("ana@empresa.com")), undefined);
});

test("#432: o e-mail compara sem diferenciar maiúsculas nem espaços", () => {
  assert.equal(outraConta({ conta: " Ana@Empresa.com" }, auth("ana@empresa.com ")), undefined);
});

test("#432: outra conta logada devolve o e-mail da dona", () => {
  assert.equal(outraConta({ conta: "ana@empresa.com" }, auth("bruno@empresa.com")), "ana@empresa.com");
});

test("#432: gravação de antes desta versão, sem dona, segue como antes", () => {
  assert.equal(outraConta({}, auth("bruno@empresa.com")), undefined);
  assert.equal(outraConta(undefined, auth("bruno@empresa.com")), undefined);
});

test("#432: ninguém logado não bloqueia aqui (a tela de entrar vem antes)", () => {
  assert.equal(outraConta({ conta: "ana@empresa.com" }, null), undefined);
  assert.equal(outraConta({ conta: "ana@empresa.com" }, undefined), undefined);
});

test("#432: a mensagem diz de quem é a gravação e o que fazer", () => {
  assert.equal(msgOutraConta("ana@empresa.com"), "Esta gravação é da conta ana@empresa.com. Entre nessa conta para enviar.");
});
