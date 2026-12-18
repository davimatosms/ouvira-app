import { test } from "node:test";
import assert from "node:assert/strict";
import { remetentePermitido } from "../src/remetente";

const ID = "abcdefghijklmnop";
const ctx = { extensionId: ID, tabGravada: 7 };
const offscreen = { id: ID, url: `chrome-extension://${ID}/offscreen.html` };
const popup = { id: ID, url: `chrome-extension://${ID}/popup.html` };
const pilula = (tab: number) => ({ id: ID, url: "https://meet.google.com/abc-defg-hij", tab: { id: tab } });
const bg = (type: string) => ({ to: "background", type });

test("mensagens do offscreen só valem vindas do offscreen.html", () => {
  for (const t of ["upload-done", "upload-error", "upload-progress", "upload-delayed", "live-on", "live-off", "sem-som", "selo", "nivel", "microfone-padrao", "falantes"]) {
    assert.equal(remetentePermitido(bg(t), offscreen, ctx), true, `${t} do offscreen`);
    assert.equal(remetentePermitido(bg(t), popup, ctx), false, `${t} do popup`);
    assert.equal(remetentePermitido(bg(t), pilula(7), ctx), false, `${t} da pílula`);
  }
});

test("o popup continua mandando tudo que manda hoje", () => {
  for (const t of ["start", "stop", "pause", "resume", "dismiss", "retry-upload", "email-start"]) {
    assert.equal(remetentePermitido(bg(t), popup, ctx), true, t);
  }
  // Sem gravação também: começar a gravar vem do popup.
  assert.equal(remetentePermitido(bg("start"), popup, { extensionId: ID }), true);
  // O popup aberto numa aba (chrome-extension://.../popup.html) continua sendo página da extensão.
  assert.equal(remetentePermitido(bg("stop"), { ...popup, tab: { id: 99 } }, ctx), true);
});

test("a pílula só para, pausa ou retoma a aba que está gravando", () => {
  for (const t of ["stop", "pause", "resume"]) {
    assert.equal(remetentePermitido(bg(t), pilula(7), ctx), true, `${t} da aba gravada`);
    assert.equal(remetentePermitido(bg(t), pilula(8), ctx), false, `${t} de outra aba`);
    assert.equal(remetentePermitido(bg(t), pilula(7), { extensionId: ID }), false, `${t} sem gravação`);
  }
  assert.equal(remetentePermitido(bg("whoami"), pilula(8), ctx), true, "whoami de qualquer aba");
});

test("a pílula não manda o que é do popup", () => {
  for (const t of ["start", "dismiss", "retry-upload", "email-start"]) {
    assert.equal(remetentePermitido(bg(t), pilula(7), ctx), false, t);
  }
});

test("outro remetente ou mensagem estranha é recusado", () => {
  assert.equal(remetentePermitido(bg("stop"), { ...popup, id: "outra" }, ctx), false, "outra extensão");
  assert.equal(remetentePermitido(bg("stop"), { ...pilula(7), id: undefined }, ctx), false, "sem id");
  assert.equal(remetentePermitido(bg("upload-done"), { id: ID, url: `chrome-extension://outra/offscreen.html` }, ctx), false);
  assert.equal(remetentePermitido(bg("upload-done"), { id: ID, url: `chrome-extension://${ID}/offscreen.html.evil` }, ctx), false);
  assert.equal(remetentePermitido(bg("stop"), { id: ID }, ctx), false, "sem url nem aba");
  assert.equal(remetentePermitido({ to: "offscreen", type: "stop" }, popup, ctx), false);
  assert.equal(remetentePermitido({ to: "background" }, popup, ctx), false);
});

test("descartar a gravação (#357) só vem do popup, nunca da aba", () => {
  assert.equal(remetentePermitido(bg("discard"), popup, ctx), true);
  assert.equal(remetentePermitido(bg("discard"), pilula(7), ctx), false);
  assert.equal(remetentePermitido(bg("discard"), offscreen, ctx), false);
});
