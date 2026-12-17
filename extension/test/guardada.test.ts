import { test } from "node:test";
import assert from "node:assert/strict";
import { aoReabrir, MSG_CHROME_FECHOU } from "../src/guardada";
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
