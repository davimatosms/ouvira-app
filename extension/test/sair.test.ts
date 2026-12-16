import { test } from "node:test";
import assert from "node:assert/strict";
import { avatarSair, botaoComFoco, mostrarConfirmacao, perguntaSair, saidaBloqueada, TITULO_SAIR_BLOQUEADO } from "../src/sair";
import type { RecState } from "../src/types";

const rec = (status: RecState["status"]) => ({ status } as RecState);

test("gravando, pausado ou enviando: não dá para sair", () => {
  for (const s of ["recording", "paused", "uploading"] as const) assert.equal(saidaBloqueada(rec(s)), true, s);
  for (const s of ["done", "error"] as const) assert.equal(saidaBloqueada(rec(s)), false, s);
  assert.equal(saidaBloqueada(undefined), false);
});

test("avatar desabilitado durante a gravação, com o motivo no título", () => {
  const b = avatarSair("ana@empresa.com", rec("recording"));
  assert.equal(b.disabled, true);
  assert.equal(b.title, TITULO_SAIR_BLOQUEADO);
  assert.match(b.title, /depois de parar a gravação/);
});

test("fora da gravação o avatar abre a confirmação", () => {
  const b = avatarSair("ana@empresa.com");
  assert.equal(b.disabled, false);
  assert.equal(b.title, "ana@empresa.com · sair da conta");
  assert.equal(b.label, "Sair da conta");
  assert.equal(perguntaSair("ana@empresa.com"), "Sair da conta ana@empresa.com?");
});

test("um clique só abre a confirmação; ela some se a gravação começar", () => {
  assert.equal(mostrarConfirmacao(false), false);
  assert.equal(mostrarConfirmacao(true), true);
  assert.equal(mostrarConfirmacao(true, rec("done")), true);
  assert.equal(mostrarConfirmacao(true, rec("recording")), false);
});

test("o foco começa em Cancelar e fica em Sair se a pessoa foi para lá antes de um render", () => {
  assert.equal(botaoComFoco(null), "sair-cancelar");
  assert.equal(botaoComFoco("sair-cancelar"), "sair-cancelar");
  assert.equal(botaoComFoco("sair-confirmar"), "sair-confirmar");
  assert.equal(botaoComFoco("avatar"), "sair-cancelar");
});
