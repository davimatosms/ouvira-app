import { test } from "node:test";
import assert from "node:assert/strict";
import { acaoDoTique, ESPERA_REENVIO_MS, htmlDoReenvio, segundosParaReenviar, textoReenvio } from "../src/reenvio";

test("logo depois de pedir o código mostra 1:00, não 0:60", () => {
  const agora = 1_000_000;
  const s = segundosParaReenviar(agora + ESPERA_REENVIO_MS, agora);
  assert.equal(s, 60);
  assert.equal(textoReenvio(s), "Reenviar em 1:00");
});

test("conta em minutos e segundos", () => {
  assert.equal(textoReenvio(59), "Reenviar em 0:59");
  assert.equal(textoReenvio(9), "Reenviar em 0:09");
  assert.equal(textoReenvio(1), "Reenviar em 0:01");
  assert.equal(textoReenvio(125), "Reenviar em 2:05");
});

test("segundos arredondam para cima e nunca ficam negativos", () => {
  assert.equal(segundosParaReenviar(10_500, 10_000), 1);
  assert.equal(segundosParaReenviar(10_000, 10_000), 0);
  assert.equal(segundosParaReenviar(5_000, 10_000), 0);
  assert.equal(textoReenvio(-3), "Reenviar em 0:00");
});

test("o relógio atualiza o texto enquanto falta tempo", () => {
  assert.equal(acaoDoTique(1, false), "texto");
  assert.equal(acaoDoTique(60, false), "texto");
});

test("um tique atrasado ainda mostra o botão, mesmo segundos depois do fim", () => {
  const fim = 100_000;
  // último tique em 0:01, o seguinte atrasa e cai 1,8 s depois do fim
  assert.equal(acaoDoTique(segundosParaReenviar(fim, fim - 200), false), "texto");
  assert.equal(acaoDoTique(segundosParaReenviar(fim, fim + 1_800), false), "botao");
  assert.equal(acaoDoTique(segundosParaReenviar(fim, fim + 30_000), false), "botao");
});

test("com o botão já na tela, o relógio não desenha de novo", () => {
  assert.equal(acaoDoTique(0, true), "nada");
});

test("o trecho de reenvio é o texto do contador ou o botão, sem mexer no resto da tela", () => {
  const esc = (t: string) => t.replace(/</g, "&lt;");
  assert.equal(htmlDoReenvio(42, esc), "Reenviar em 0:42");
  const botao = htmlDoReenvio(0, esc);
  assert.match(botao, /^<button type="button" class="link" id="reenvia">Reenviar código<\/button>$/);
  assert.doesNotMatch(botao, /caixas|input/);
});
