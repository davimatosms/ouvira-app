import { test } from "node:test";
import assert from "node:assert/strict";
import { AvisoAoSair, deveAvisarAoSair, type AlvoDeEventos } from "../src/aviso-saida";

function alvoFalso() {
  const ouvintes = new Set<(e: BeforeUnloadEvent) => void>();
  const alvo: AlvoDeEventos = {
    addEventListener: (_t, fn) => { ouvintes.add(fn); },
    removeEventListener: (_t, fn) => { ouvintes.delete(fn); },
  };
  return { alvo, ouvintes };
}

test("avisa só enquanto esta aba grava, pausada inclusive", () => {
  assert.equal(deveAvisarAoSair("recording", 7, 7), true);
  assert.equal(deveAvisarAoSair("paused", 7, 7), true);
  assert.equal(deveAvisarAoSair("recording", 7, 8), false, "gravação de outra aba");
  assert.equal(deveAvisarAoSair("uploading", 7, 7), false, "parou e está enviando");
  assert.equal(deveAvisarAoSair("done", 7, 7), false);
  assert.equal(deveAvisarAoSair(undefined, undefined, 7), false, "sem gravação");
  assert.equal(deveAvisarAoSair("recording", 7, null), false, "aba desconhecida");
});

test("liga uma vez ao gravar e desliga ao parar", () => {
  const { alvo, ouvintes } = alvoFalso();
  const aviso = new AvisoAoSair(alvo);
  aviso.sincronizar(true);
  aviso.sincronizar(true); // pausar/retomar redesenha a pílula: continua um ouvinte só
  assert.equal(ouvintes.size, 1);
  assert.equal(aviso.ativo, true);
  aviso.sincronizar(false);
  assert.equal(ouvintes.size, 0);
  assert.equal(aviso.ativo, false);
});

test("o ouvinte pede a confirmação do navegador", () => {
  const { alvo, ouvintes } = alvoFalso();
  new AvisoAoSair(alvo).sincronizar(true);
  let impedido = false;
  const evento = { preventDefault: () => { impedido = true; }, returnValue: "x" } as unknown as BeforeUnloadEvent;
  [...ouvintes][0]!(evento);
  assert.equal(impedido, true);
  assert.equal(evento.returnValue, "");
});
