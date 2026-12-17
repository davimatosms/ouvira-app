import { test } from "node:test";
import assert from "node:assert/strict";
import { erroEmails, lerEmails } from "../lib/emailsParticipantes.ts";

test("separa por vírgula, ponto e vírgula, espaço e linha, sem repetir", () => {
  const r = lerEmails("ana@cliente.com, Bruno@Cliente.com;carla@x.com.br\n ana@cliente.com  dani@y.io");
  assert.deepEqual(r.emails, ["ana@cliente.com", "bruno@cliente.com", "carla@x.com.br", "dani@y.io"]);
  assert.deepEqual(r.invalidos, []);
  assert.equal(erroEmails(r), null);
});

test("aceita o formato Nome <email> colado de um convite", () => {
  const r = lerEmails("Ana Souza <ana@cliente.com>, João Batista <jb@empresa.com>");
  assert.deepEqual(r.emails, ["ana@cliente.com", "jb@empresa.com"]);
  assert.deepEqual(r.invalidos, []);
});

test("campo vazio não é erro", () => {
  const r = lerEmails("   \n ");
  assert.deepEqual(r, { emails: [], invalidos: [] });
  assert.equal(erroEmails(r), null);
});

test("aponta o que não é e-mail", () => {
  const r = lerEmails("ana@cliente.com, nao-e-email, bruno@");
  assert.deepEqual(r.emails, ["ana@cliente.com"]);
  assert.deepEqual(r.invalidos, ["nao-e-email", "bruno@"]);
  assert.equal(erroEmails(r), "Confira estes e-mails: nao-e-email, bruno@");
  assert.equal(erroEmails(lerEmails("x")), "Confira este e-mail: x");
});

test("recusa mais de 50 e-mails", () => {
  const muitos = Array.from({ length: 51 }, (_, i) => `p${i}@x.com`).join(", ");
  assert.equal(erroEmails(lerEmails(muitos)), "Informe até 50 e-mails de participantes.");
});
