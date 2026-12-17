// #194: o que o atalho de teclado faz em cada situação.
import { test } from "node:test";
import assert from "node:assert/strict";
import { chaveReuniao, decidirAtalho, decidirPausa, detectPlatform, teclaDoComando, tituloReuniao, type Avisado } from "../src/atalho";
import type { RecState } from "../src/types";

const MEET = "https://meet.google.com/abc-defg-hij?authuser=0";
const tab = { id: 7, url: MEET };
const avisado: Avisado = { tabId: 7, reuniao: "https://meet.google.com/abc-defg-hij", meetingType: "daily", mic: false };
const rec = (status: RecState["status"]) => ({ status } as RecState);

test("gravação em andamento ou pausada: o atalho para", () => {
  assert.equal(decidirAtalho({ rec: rec("recording"), logado: true, tab }), "parar");
  assert.equal(decidirAtalho({ rec: rec("paused"), logado: false, tab }), "parar");
});

test("já avisou nesta aba e nesta reunião: grava direto", () => {
  assert.equal(decidirAtalho({ logado: true, tab, avisado }), "gravar");
  assert.equal(decidirAtalho({ rec: rec("done"), logado: true, tab, avisado }), "gravar");
});

test("sem aviso, outra aba ou outra reunião: abre o consentimento", () => {
  assert.equal(decidirAtalho({ logado: true, tab }), "consentimento");
  assert.equal(decidirAtalho({ logado: true, tab: { id: 8, url: MEET }, avisado }), "consentimento");
  assert.equal(decidirAtalho({ logado: true, tab: { id: 7, url: "https://meet.google.com/xyz-abcd-efg" }, avisado }), "consentimento");
});

test("sem login, enviando ou com envio pendente: abre o popup", () => {
  assert.equal(decidirAtalho({ logado: false, tab, avisado }), "popup");
  assert.equal(decidirAtalho({ rec: rec("uploading"), logado: true, tab, avisado }), "popup");
  assert.equal(decidirAtalho({ rec: rec("error"), logado: true, tab, avisado }), "popup");
});

test("aba que não dá para gravar: selo de aviso", () => {
  assert.equal(decidirAtalho({ logado: true, tab: { id: 3, url: "chrome://extensions/" } }), "aba-invalida");
  assert.equal(decidirAtalho({ logado: true, tab: { url: MEET } }), "aba-invalida");
  assert.equal(decidirAtalho({ logado: true }), "aba-invalida");
});

test("chave da reunião ignora busca e fragmento; plataforma e título", () => {
  assert.equal(chaveReuniao(MEET + "#x"), "https://meet.google.com/abc-defg-hij");
  assert.equal(chaveReuniao("lixo"), "");
  assert.deepEqual(detectPlatform(MEET), { ok: true, name: "Google Meet" });
  assert.equal(tituloReuniao("daily", new Date(2026, 11, 15)), "Daily · 15/12/2026");
});

test("atalho de pausar (#309): pausa o que grava, retoma o pausado, nada fora da gravação", () => {
  const rec = (status: RecState["status"]) => ({ status }) as RecState;
  assert.equal(decidirPausa(rec("recording")), "pause");
  assert.equal(decidirPausa(rec("paused")), "resume");
  assert.equal(decidirPausa(rec("uploading")), "nada");
  assert.equal(decidirPausa(rec("error")), "nada");
  assert.equal(decidirPausa(undefined), "nada");
});

test("tecla de cada comando pelo nome, não pela ordem", () => {
  const comandos = [{ name: "pausar", shortcut: "Alt+Shift+P" }, { name: "gravar", shortcut: "Alt+Shift+O" }, { name: "_execute_action" }];
  assert.equal(teclaDoComando(comandos, "gravar"), "Alt+Shift+O");
  assert.equal(teclaDoComando(comandos, "pausar"), "Alt+Shift+P");
  assert.equal(teclaDoComando(comandos, "_execute_action"), "");
  assert.equal(teclaDoComando([], "pausar"), "");
});
