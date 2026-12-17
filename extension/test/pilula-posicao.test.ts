import { test } from "node:test";
import assert from "node:assert/strict";
import { Arraste, LIMIAR_ARRASTE, gravarPosicao, lerPosicao, limitar, plataformaDaPagina } from "../src/pilula-posicao";

test("plataforma pela página: uma chave para cada uma", () => {
  assert.equal(plataformaDaPagina("meet.google.com"), "meet");
  assert.equal(plataformaDaPagina("teams.microsoft.com"), "teams");
  assert.equal(plataformaDaPagina("teams.live.com"), "teams");
  assert.equal(plataformaDaPagina("teams.cloud.microsoft"), "teams"); // endereço novo (#396)
  assert.equal(plataformaDaPagina("Teams.Cloud.Microsoft"), "teams");
  assert.equal(plataformaDaPagina("notzoom.us"), "notzoom.us");
  assert.equal(plataformaDaPagina("app.zoom.us"), "zoom");
  assert.equal(plataformaDaPagina("exemplo.com"), "exemplo.com");
});

test("limitar mantém a pílula inteira dentro da janela", () => {
  const t = { w: 280, h: 44 }, j = { w: 1280, h: 720 };
  assert.deepEqual(limitar({ x: -50, y: -10 }, t, j), { x: 8, y: 8 });
  assert.deepEqual(limitar({ x: 5000, y: 5000 }, t, j), { x: 1280 - 280 - 8, y: 720 - 44 - 8 });
  assert.deepEqual(limitar({ x: 300.4, y: 200.6 }, t, j), { x: 300, y: 201 });
  // Janela menor que a pílula: fica colada na margem, sem número negativo.
  assert.deepEqual(limitar({ x: 100, y: 100 }, t, { w: 200, h: 30 }), { x: 8, y: 8 });
});

test("lerPosicao aceita só o formato gravado", () => {
  assert.deepEqual(lerPosicao({ meet: { x: 10, y: 20 } }, "meet"), { x: 10, y: 20 });
  assert.equal(lerPosicao({ meet: { x: 10, y: 20 } }, "teams"), null);
  assert.equal(lerPosicao({ meet: { x: "10", y: 20 } }, "meet"), null);
  assert.equal(lerPosicao({ meet: { x: NaN, y: 20 } }, "meet"), null);
  assert.equal(lerPosicao(undefined, "meet"), null);
});

test("gravarPosicao troca só a plataforma e null apaga", () => {
  const antes = { meet: { x: 1, y: 2 }, zoom: { x: 3, y: 4 }, lixo: "x" };
  const depois = gravarPosicao(antes, "meet", { x: 50.7, y: 60 });
  assert.deepEqual(depois, { meet: { x: 51, y: 60 }, zoom: { x: 3, y: 4 } });
  assert.deepEqual(antes.meet, { x: 1, y: 2 }); // não muda o recebido
  assert.deepEqual(gravarPosicao(depois, "meet", null), { zoom: { x: 3, y: 4 } });
  assert.deepEqual(gravarPosicao(null, "teams", { x: 0, y: 0 }), { teams: { x: 0, y: 0 } });
});

test("Arraste só começa depois do limiar e soma o deslocamento", () => {
  const a = new Arraste({ x: 100, y: 100 }, { x: 900, y: 64 });
  assert.equal(a.mover({ x: 100 + LIMIAR_ARRASTE - 1, y: 100 }), null);
  assert.equal(a.arrastando, false);
  assert.deepEqual(a.mover({ x: 80, y: 130 }), { x: 880, y: 94 });
  assert.equal(a.arrastando, true);
  // Depois de começar, até um movimento pequeno conta.
  assert.deepEqual(a.mover({ x: 101, y: 100 }), { x: 901, y: 64 });
});
