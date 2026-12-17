import { test } from "node:test";
import assert from "node:assert/strict";
import { aoAtualizar, aoReabrir, comoBaixar, MSG_CHROME_FECHOU, MSG_GUARDADA } from "../src/guardada";
import { MSG_CAPTURA_PERDIDA } from "../src/captura-perdida";
import type { RecState } from "../src/types";

const base: RecState = {
  status: "uploading", tabId: 7, platform: "meet", title: "Daily", type: "daily",
  startedAt: 1_000, accumulatedMs: 1_800_000, progress: 0.6, uploadedBytes: 6, totalBytes: 10,
};

test("sem gravação guardada: limpa, como antes", () => {
  assert.equal(aoReabrir(base, false), undefined);
  assert.equal(aoReabrir({ ...base, status: "error", retryable: true }, false), undefined);
  assert.equal(aoReabrir(undefined, true), undefined);
});

test("envio pela metade com a gravação guardada: vira erro com tentar de novo", () => {
  const r = aoReabrir(base, true)!;
  assert.equal(r.status, "error");
  assert.equal(r.retryable, true);
  assert.equal(r.error, MSG_CHROME_FECHOU);
  assert.equal(r.progress, 0);
  assert.equal(r.uploadedBytes, 0);
  assert.equal(r.accumulatedMs, 1_800_000); // o tempo gravado não muda
  assert.equal(r.title, "Daily");
});

test("erro com tentar de novo: continua, sem o endereço para baixar que morreu", () => {
  const antes: RecState = { ...base, status: "error", error: "Sem internet.", retryable: true, downloadUrl: "blob:x", adiadoAte: 5 };
  const r = aoReabrir(antes, true)!;
  assert.equal(r.status, "error");
  assert.equal(r.error, "Sem internet.");
  assert.equal(r.retryable, true);
  assert.equal(r.downloadUrl, undefined);
  assert.equal(r.adiadoAte, undefined);
});

test("gravando, pausada, pronta ou erro sem tentar de novo: limpa", () => {
  for (const status of ["recording", "paused", "done"] as const) assert.equal(aoReabrir({ ...base, status }, true), undefined);
  assert.equal(aoReabrir({ ...base, status: "error", retryable: false }, true), undefined);
});

test("#423 atualização: gravando ou pausada vira a captura perdida, com o tempo congelado", () => {
  const gravando: RecState = { ...base, status: "recording", startedAt: 10_000, accumulatedMs: 60_000 };
  const r = aoAtualizar(gravando, false, 40_000)!;
  assert.equal(r.status, "error");
  assert.equal(r.error, MSG_CAPTURA_PERDIDA);
  assert.equal(r.retryable, false);
  assert.equal(r.accumulatedMs, 90_000);
  assert.equal(aoAtualizar({ ...base, status: "paused" }, true)!.error, MSG_CAPTURA_PERDIDA);
});

test("#423 atualização: pronta ou erro sem tentar de novo ficam como estão", () => {
  const pronta: RecState = { ...base, status: "done", meetingId: "m1" };
  assert.deepEqual(aoAtualizar(pronta, false), pronta);
  const erro: RecState = { ...base, status: "error", error: "A gravação ficou vazia.", retryable: false };
  assert.deepEqual(aoAtualizar(erro, false), erro);
  assert.equal(aoAtualizar(undefined, true), undefined);
});

test("#423 atualização: com a gravação guardada, segue a regra de reabrir", () => {
  const erro: RecState = { ...base, status: "error", error: "Sem internet.", retryable: true, downloadUrl: "blob:x" };
  assert.deepEqual(aoAtualizar(erro, true), aoReabrir(erro, true));
  assert.equal(aoAtualizar(base, true)!.error, MSG_CHROME_FECHOU);
});

test("#423 atualização: enviando ou erro sem gravação guardada não tem o que reenviar", () => {
  for (const r of [base, { ...base, status: "error" as const, retryable: true, downloadUrl: "blob:x" }]) {
    const x = aoAtualizar(r, false)!;
    assert.equal(x.error, MSG_CAPTURA_PERDIDA);
    assert.equal(x.retryable, false);
    assert.equal(x.downloadUrl, undefined);
  }
});

test("#434: com o endereço do offscreen, baixa pelo link de sempre", () => {
  assert.equal(comoBaixar({ downloadUrl: "blob:x" }, true), "link");
  assert.equal(comoBaixar({ downloadUrl: "blob:x" }, false), "link");
});

test("#434: sem o endereço (o Chrome reabriu), baixa o que ficou guardado", () => {
  assert.equal(comoBaixar({}, true), "guardada");
});

test("#434: sem endereço e sem gravação guardada, não oferece baixar", () => {
  assert.equal(comoBaixar({}, false), "nada");
});

test("#436: o texto da gravação guardada não promete só até fechar o Chrome", () => {
  assert.doesNotMatch(MSG_GUARDADA, /Chrome estiver aberto/);
  assert.match(MSG_GUARDADA, /até ser enviado ou descartado/);
});
