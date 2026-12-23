import { test } from "node:test";
import assert from "node:assert/strict";
import { avisoEquipes } from "../lib/excluirConta.ts";

const t = (name, role, memberCount) => ({ name, role, memberCount });

test("sem equipe própria com outros membros não há aviso", () => {
  assert.equal(avisoEquipes([]), "");
  assert.equal(avisoEquipes([t("Só eu", "dono", 1), t("Dos outros", "membro", 5)]), "");
});

test("dono com membros é avisado de que a equipe some para eles", () => {
  assert.equal(avisoEquipes([t("Vendas", "dono", 2)]), "Você é dono da equipe Vendas (mais 1 pessoa). Excluir sua conta apaga a equipe também para os membros.");
  assert.match(avisoEquipes([t("Vendas", "dono", 3), t("Produto", "dono", 4)]), /equipes Vendas \(mais 2 pessoas\), Produto \(mais 3 pessoas\)/);
});
