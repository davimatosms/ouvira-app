import { test } from "node:test";
import assert from "node:assert/strict";
import { textoDoSelo, textoDosMinutos } from "../src/selo";
import type { RecState } from "../src/types";

const MIN = 60_000;
const rec = (status: RecState["status"], accumulatedMs: number, startedAt = 0) => ({ status, accumulatedMs, startedAt } as RecState);

test("minutos inteiros até 99, depois horas", () => {
  assert.equal(textoDosMinutos(0), "0m");
  assert.equal(textoDosMinutos(59_999), "0m");
  assert.equal(textoDosMinutos(MIN), "1m");
  assert.equal(textoDosMinutos(12 * MIN + 30_000), "12m");
  assert.equal(textoDosMinutos(99 * MIN + 59_000), "99m");
  assert.equal(textoDosMinutos(100 * MIN), "1h");
  assert.equal(textoDosMinutos(125 * MIN), "2h");
  assert.equal(textoDosMinutos(-5), "0m");
});

test("gravando conta o tempo desde o último início, somado ao acumulado", () => {
  assert.equal(textoDoSelo(rec("recording", 10 * MIN, 1_000), 1_000 + 2 * MIN), "12m");
});

test("pausado mostra II; fora da gravação, sem selo", () => {
  assert.equal(textoDoSelo(rec("paused", 40 * MIN)), "II");
  assert.equal(textoDoSelo(rec("uploading", 40 * MIN)), "");
  assert.equal(textoDoSelo(rec("done", 40 * MIN)), "");
  assert.equal(textoDoSelo(undefined), "");
});
