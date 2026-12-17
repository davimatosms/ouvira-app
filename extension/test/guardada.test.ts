import { test } from "node:test";
import assert from "node:assert/strict";
import {
  aoAtualizar, aoReabrir, capturaPerdidaOuGuardada, comoBaixar, chaveTrecho, MSG_CAPTURA_PAROU_GUARDADA, guardaTrechos, MSG_CHROME_FECHOU, MSG_FECHOU_GRAVANDO, MSG_GUARDADA,
} from "../src/guardada";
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

test("pronta ou erro sem tentar de novo: limpa", () => {
  assert.equal(aoReabrir({ ...base, status: "done" }, true), undefined);
  assert.equal(aoReabrir({ ...base, status: "error", retryable: false }, true), undefined);
});

test("#423 atualização: gravando ou pausada vira a captura perdida, com o tempo congelado", () => {
  const gravando: RecState = { ...base, status: "recording", startedAt: 10_000, accumulatedMs: 60_000 };
  const r = aoAtualizar(gravando, false, 40_000)!;
  assert.equal(r.status, "error");
  assert.equal(r.error, MSG_CAPTURA_PERDIDA);
  assert.equal(r.retryable, false);
  assert.equal(r.accumulatedMs, 90_000);
  assert.equal(aoAtualizar({ ...base, status: "paused" }, false)!.error, MSG_CAPTURA_PERDIDA);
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

test("#439: fechou gravando com trechos guardados: vira erro com tentar de novo e o tempo salvo", () => {
  const gravando: RecState = { ...base, status: "recording", startedAt: 10_000, accumulatedMs: 0, live: true, liveError: "caiu" };
  const r = aoReabrir(gravando, true, 1_500_000)!;
  assert.equal(r.status, "error");
  assert.equal(r.retryable, true);
  assert.equal(r.error, MSG_FECHOU_GRAVANDO);
  assert.equal(r.accumulatedMs, 1_500_000);
  assert.equal(r.live, false); // vai inteira, como uma gravação normal
  assert.equal(r.liveError, undefined);
  assert.equal(r.title, "Daily");
});

test("#439: pausada com trechos e sem o tempo salvo usa o tempo do estado", () => {
  const r = aoReabrir({ ...base, status: "paused", accumulatedMs: 600_000 }, true)!;
  assert.equal(r.error, MSG_FECHOU_GRAVANDO);
  assert.equal(r.accumulatedMs, 600_000);
});

test("#439: gravando sem nada guardado limpa ao reabrir e vira captura perdida ao atualizar", () => {
  assert.equal(aoReabrir({ ...base, status: "recording" }, false), undefined);
  assert.equal(aoAtualizar({ ...base, status: "recording" }, false)!.error, MSG_CAPTURA_PERDIDA);
});

test("#439: atualização no meio da gravação com trechos guardados segue com tentar de novo", () => {
  const r = aoAtualizar({ ...base, status: "recording" }, true, 50_000, 120_000)!;
  assert.equal(r.error, MSG_FECHOU_GRAVANDO);
  assert.equal(r.retryable, true);
  assert.equal(r.accumulatedMs, 120_000);
});

test("#439: trechos só sem o ao vivo ou depois que ele caiu", () => {
  assert.equal(guardaTrechos(null), true);
  assert.equal(guardaTrechos({ lost: null }), false);
  assert.equal(guardaTrechos({ lost: { reason: "erro" } }), true);
});

test("#439: as chaves dos trechos ficam em ordem de texto, que é a ordem do IndexedDB", () => {
  const chaves = [0, 1, 9, 10, 99, 100, 12345].map(chaveTrecho);
  assert.deepEqual([...chaves].sort(), chaves);
  assert.equal(chaveTrecho(3), "gravando-000003");
});

test("#446: captura caiu com o Chrome aberto e trechos guardados: tentar de novo com o tempo salvo", () => {
  for (const status of ["recording", "paused", "uploading"] as const) {
    const r = capturaPerdidaOuGuardada({ ...base, status, live: true }, true, 300_000, 50_000);
    assert.equal(r.status, "error");
    assert.equal(r.retryable, true);
    assert.equal(r.error, MSG_CAPTURA_PAROU_GUARDADA);
    assert.equal(r.accumulatedMs, 300_000);
    assert.equal(r.live, false);
    assert.equal(r.progress, 0);
  }
});

test("#446: sem o tempo salvo, usa o tempo gravado até agora", () => {
  const gravando: RecState = { ...base, status: "recording", startedAt: 10_000, accumulatedMs: 60_000 };
  assert.equal(capturaPerdidaOuGuardada(gravando, true, undefined, 40_000).accumulatedMs, 90_000);
});

test("#446: sem trechos guardados continua a captura perdida", () => {
  const r = capturaPerdidaOuGuardada({ ...base, status: "recording" }, false);
  assert.equal(r.error, MSG_CAPTURA_PERDIDA);
  assert.equal(r.retryable, false);
});
