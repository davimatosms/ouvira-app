import { test } from "node:test";
import assert from "node:assert/strict";
import { detectPlatform, fmtTime } from "../src/util";
import { fmtTime as fmtTimeDeTypes } from "../src/types";

test("detectPlatform: as três plataformas", () => {
  assert.deepEqual(detectPlatform("https://meet.google.com/abc-defg-hij"), { ok: true, name: "Google Meet" });
  assert.deepEqual(detectPlatform("https://teams.microsoft.com/l/meetup-join/x"), { ok: true, name: "Microsoft Teams" });
  assert.deepEqual(detectPlatform("https://teams.live.com/meet/123"), { ok: true, name: "Microsoft Teams" });
  assert.deepEqual(detectPlatform("https://app.zoom.us/wc/123/join"), { ok: true, name: "Zoom" });
});

test("detectPlatform: Teams no endereço novo e Zoom só no domínio dele (#396)", () => {
  assert.deepEqual(detectPlatform("https://teams.cloud.microsoft/v2/"), { ok: true, name: "Microsoft Teams" });
  assert.deepEqual(detectPlatform("https://x.teams.cloud.microsoft/"), { ok: true, name: "Microsoft Teams" });
  assert.deepEqual(detectPlatform("https://teams.cloud.microsoft.evil.com/"), { ok: true, name: "teams.cloud.microsoft.evil.com" });
  assert.deepEqual(detectPlatform("https://zoom.us/j/1"), { ok: true, name: "Zoom" });
  assert.deepEqual(detectPlatform("https://notzoom.us/j/1"), { ok: true, name: "notzoom.us" });
});

test("detectPlatform: aba comum grava, outras não", () => {
  assert.deepEqual(detectPlatform("https://www.youtube.com/watch?v=1"), { ok: true, name: "www.youtube.com" });
  assert.deepEqual(detectPlatform("http://localhost:3000/"), { ok: true, name: "localhost" });
  assert.deepEqual(detectPlatform("chrome://extensions/"), { ok: false, name: "extensions" });
  assert.deepEqual(detectPlatform(""), { ok: false, name: "" });
  assert.deepEqual(detectPlatform("não é url"), { ok: false, name: "" });
});

test("fmtTime abaixo e acima de 1 hora", () => {
  assert.equal(fmtTime(0), "00:00:00");
  assert.equal(fmtTime(59_999), "00:00:59");
  assert.equal(fmtTime(65_000), "00:01:05");
  assert.equal(fmtTime(3_599_000), "00:59:59");
  assert.equal(fmtTime(3_600_000), "01:00:00");
  assert.equal(fmtTime(3_725_400), "01:02:05");
  assert.equal(fmtTime(36_000_000), "10:00:00");
});

test("fmtTime continua exportada por types", () => {
  assert.equal(fmtTimeDeTypes, fmtTime);
});
