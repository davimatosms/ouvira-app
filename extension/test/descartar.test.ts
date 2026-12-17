import { test } from "node:test";
import assert from "node:assert/strict";
import { avisoDoDescarte, focoDoDescarte, podeDescartar } from "../src/descartar";
import type { RecState } from "../src/types";

const rec = (status: RecState["status"]) => ({ status } as RecState);

test("dá para descartar gravando ou pausada, não enviando nem depois", () => {
  assert.equal(podeDescartar(rec("recording")), true);
  assert.equal(podeDescartar(rec("paused")), true);
  assert.equal(podeDescartar(rec("uploading")), false);
  assert.equal(podeDescartar(rec("done")), false);
  assert.equal(podeDescartar(rec("error")), false);
  assert.equal(podeDescartar(undefined), false);
});

test("sem ao vivo: nada foi enviado", () => {
  const a = avisoDoDescarte({ ok: true, aoVivo: false, apagouAoVivo: false });
  assert.equal(a.tipo, "ok");
  assert.match(a.texto, /Nada desta reunião foi enviado/);
});

test("ao vivo: só diz que apagou o do servidor com a confirmação dele", () => {
  assert.equal(avisoDoDescarte({ ok: true, aoVivo: true, apagouAoVivo: true }).tipo, "ok");
  const falhou = avisoDoDescarte({ ok: true, aoVivo: true, apagouAoVivo: false });
  assert.equal(falhou.tipo, "aviso");
  assert.match(falhou.texto, /não conseguimos confirmar/);
  assert.match(falhou.texto, /apague por lá/);
});

test("descarte que não rodou avisa para tentar de novo", () => {
  assert.equal(avisoDoDescarte(undefined).tipo, "aviso");
  assert.match(avisoDoDescarte({ ok: false, aoVivo: false, apagouAoVivo: false }).texto, /Tente de novo/);
});

test("o foco começa em Cancelar e fica em Apagar se a pessoa já estava lá", () => {
  assert.equal(focoDoDescarte(null), "descartar-cancelar");
  assert.equal(focoDoDescarte("descartar-cancelar"), "descartar-cancelar");
  assert.equal(focoDoDescarte("descartar-apagar"), "descartar-apagar");
});
