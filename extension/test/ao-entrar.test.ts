import { test } from "node:test";
import assert from "node:assert/strict";
import { reenviarAoEntrar } from "../src/ao-entrar";
import type { RecState } from "../src/types";

const MSG = "Sua sessão expirou. Entre de novo.";
const base = {
  tabId: 1, platform: "Google Meet", title: "Daily", type: "daily", startedAt: 0, accumulatedMs: 60_000,
  progress: 0, uploadedBytes: 0, totalBytes: 0,
} as unknown as RecState;

test("gravação guardada por sessão expirada vai sozinha ao entrar (#403)", () => {
  assert.equal(reenviarAoEntrar({ ...base, status: "error", retryable: true, error: MSG }, MSG), true);
});

test("outros erros de envio esperam o botão Tentar de novo", () => {
  assert.equal(reenviarAoEntrar({ ...base, status: "error", retryable: true, error: "Não conseguimos falar com o Ouvira agora." }, MSG), false);
});

test("sem gravação guardada, nada é reenviado", () => {
  assert.equal(reenviarAoEntrar(undefined, MSG), false);
  assert.equal(reenviarAoEntrar({ ...base, status: "error", retryable: false, error: MSG }, MSG), false);
  assert.equal(reenviarAoEntrar({ ...base, status: "recording" }, MSG), false);
  assert.equal(reenviarAoEntrar({ ...base, status: "done" }, MSG), false);
});
