import { test } from "node:test";
import assert from "node:assert/strict";
import { aposPausaRecusada, capturaPerdida, MSG_CAPTURA_PERDIDA, reenvioNaoComecou, respondeuOk } from "../src/captura-perdida";
import type { RecState } from "../src/types";

const base: RecState = {
  status: "recording", tabId: 7, platform: "meet", title: "Reunião", type: "geral",
  startedAt: 1_000, accumulatedMs: 60_000, progress: 0.4, uploadedBytes: 0, totalBytes: 0,
};

test("só conta como ok quando o offscreen responde ok", async () => {
  assert.equal(await respondeuOk(Promise.resolve({ ok: true })), true);
  assert.equal(await respondeuOk(Promise.resolve({ ok: false })), false);
  assert.equal(await respondeuOk(Promise.resolve(undefined)), false); // ninguém respondeu
  assert.equal(await respondeuOk(Promise.reject(new Error("Receiving end does not exist."))), false);
});

test("gravando: vira erro sem tentar de novo e congela o tempo gravado", () => {
  const r = capturaPerdida(base, 31_000);
  assert.equal(r.status, "error");
  assert.equal(r.error, MSG_CAPTURA_PERDIDA);
  assert.equal(r.retryable, false);
  assert.equal(r.accumulatedMs, 90_000); // 60 s de antes + 30 s do trecho atual
  assert.equal(r.progress, 0);
  assert.equal(r.tabId, 7);
  assert.equal(r.title, "Reunião");
});

test("enviando ou pausada: mantém o tempo que já estava somado", () => {
  assert.equal(capturaPerdida({ ...base, status: "uploading" }, 999_999).accumulatedMs, 60_000);
  assert.equal(capturaPerdida({ ...base, status: "paused" }, 999_999).accumulatedMs, 60_000);
});

test("limpa o que não vale mais: envio adiado, arquivo para baixar e aviso de sem som", () => {
  const r = capturaPerdida({ ...base, status: "uploading", adiadoAte: 5, downloadUrl: "blob:x", semSom: true }, 2_000);
  assert.equal(r.adiadoAte, undefined);
  assert.equal(r.downloadUrl, undefined);
  assert.equal(r.semSom, false);
});

const falhou: RecState = {
  ...base, status: "error", error: "Sua sessão expirou.", retryable: true, downloadUrl: "blob:x", progress: 0,
};

test("#415: o reenvio não chegou ao offscreen: volta ao erro de antes, com o arquivo e o tentar de novo", () => {
  const r = reenvioNaoComecou(falhou, undefined, 999_999);
  assert.deepEqual(r, falhou);
});

test("#415: o offscreen não tem mais o áudio: vira captura perdida, sem tentar de novo nem arquivo", () => {
  const r = reenvioNaoComecou(falhou, { ok: false }, 999_999);
  assert.equal(r.status, "error");
  assert.equal(r.error, MSG_CAPTURA_PERDIDA);
  assert.equal(r.retryable, false);
  assert.equal(r.downloadUrl, undefined);
  assert.equal(r.accumulatedMs, 60_000); // o tempo gravado não muda
});

test("#426: pausa ou retomada sem o offscreen vira a captura perdida na hora", () => {
  const r = aposPausaRecusada(base, false, 31_000)!;
  assert.equal(r.status, "error");
  assert.equal(r.error, MSG_CAPTURA_PERDIDA);
  assert.equal(r.retryable, false);
  assert.equal(r.accumulatedMs, 90_000);
  assert.equal(aposPausaRecusada({ ...base, status: "paused" }, false, 31_000)!.accumulatedMs, 60_000);
});

test("#426: com o offscreen ainda aberto, nada muda", () => {
  assert.equal(aposPausaRecusada(base, true), undefined);
});
