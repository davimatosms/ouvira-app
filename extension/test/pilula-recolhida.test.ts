import { test } from "node:test";
import assert from "node:assert/strict";
import { atributosDaPilula, cliqueExpande, gravarRecolhida, lerRecolhida, rotuloRecolher } from "../src/pilula-recolhida";

test("lerRecolhida: só true conta, por plataforma", () => {
  assert.equal(lerRecolhida({ meet: true }, "meet"), true);
  assert.equal(lerRecolhida({ meet: true }, "teams"), false);
  assert.equal(lerRecolhida({ meet: "sim" }, "meet"), false);
  assert.equal(lerRecolhida(undefined, "meet"), false);
  assert.equal(lerRecolhida("x", "meet"), false);
});

test("gravarRecolhida guarda e apaga sem mexer no objeto recebido", () => {
  const antes = { teams: true, lixo: 3 };
  const depois = gravarRecolhida(antes, "meet", true);
  assert.deepEqual(depois, { teams: true, meet: true });
  assert.deepEqual(antes, { teams: true, lixo: 3 });
  assert.deepEqual(gravarRecolhida(depois, "meet", false), { teams: true });
  assert.deepEqual(gravarRecolhida(null, "zoom", false), {});
});

test("rótulo diz o que o clique faz", () => {
  assert.equal(rotuloRecolher(false), "Recolher");
  assert.equal(rotuloRecolher(true), "Expandir");
});

test("clique expande só a pílula recolhida, sem arraste e fora dos botões", () => {
  assert.equal(cliqueExpande(true, false, false), true);
  assert.equal(cliqueExpande(true, true, false), false);
  assert.equal(cliqueExpande(true, false, true), false);
  assert.equal(cliqueExpande(false, false, false), false);
});

test("#367: aberta é um grupo com nome, sem região viva; recolhida é o botão de expandir", () => {
  const aberta = atributosDaPilula(false);
  assert.equal(aberta.role, "group");
  assert.equal(aberta.label, "Gravação da Ouvira");
  assert.equal(aberta.tabIndex, null);
  const recolhida = atributosDaPilula(true);
  assert.equal(recolhida.role, "button");
  assert.equal(recolhida.label, "Expandir a pílula da gravação");
  assert.equal(recolhida.tabIndex, 0);
  for (const a of [aberta, recolhida]) assert.notEqual(a.role as string, "status");
});
