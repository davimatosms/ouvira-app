import { test } from "node:test";
import assert from "node:assert/strict";
import { distribuirDigitos, UmaPorVez } from "../src/codigo";

const vazio = ["", "", "", "", "", ""];

test("código inteiro na primeira caixa vai para as seis caixas", () => {
  const r = distribuirDigitos(vazio, 0, "123456");
  assert.deepEqual(r.valores, ["1", "2", "3", "4", "5", "6"]);
  assert.equal(r.foco, 5);
});

test("código inteiro em qualquer caixa começa na primeira", () => {
  assert.deepEqual(distribuirDigitos(vazio, 3, "654321").valores, ["6", "5", "4", "3", "2", "1"]);
});

test("ignora o que não é dígito e corta o que passar de seis", () => {
  assert.deepEqual(distribuirDigitos(vazio, 0, "12 34-56789").valores, ["1", "2", "3", "4", "5", "6"]);
});

test("pedaço do código continua da caixa onde caiu e mantém as outras", () => {
  const r = distribuirDigitos(["1", "2", "", "", "", "9"], 2, "34");
  assert.deepEqual(r.valores, ["1", "2", "3", "4", "", "9"]);
  assert.equal(r.foco, 4);
});

test("pedaço que passa da última caixa para nela", () => {
  const r = distribuirDigitos(vazio, 4, "789");
  assert.deepEqual(r.valores, ["", "", "", "", "7", "8"]);
  assert.equal(r.foco, 5);
});

test("sem dígitos não muda nada", () => {
  const r = distribuirDigitos(["1", "", "", "", "", ""], 1, "ab");
  assert.deepEqual(r.valores, ["1", "", "", "", "", ""]);
  assert.equal(r.foco, 1);
});

test("UmaPorVez: cliques durante a verificação não chamam a API de novo (#399)", async () => {
  const chamadas: string[] = [];
  let soltar!: () => void;
  const trava = new UmaPorVez((codigo: string) => {
    chamadas.push(codigo);
    return new Promise<void>((ok) => { soltar = ok; });
  });
  const a = trava.rodar("123456");
  const b = trava.rodar("123456");
  assert.equal(a, b);
  assert.equal(trava.ocupado, true);
  assert.deepEqual(chamadas, ["123456"]);
  soltar();
  await a;
  assert.equal(trava.ocupado, false);
  void trava.rodar("654321");
  assert.deepEqual(chamadas, ["123456", "654321"]);
});

test("UmaPorVez: libera depois de um erro", async () => {
  let vez = 0;
  const trava = new UmaPorVez(async () => { vez++; if (vez === 1) throw new Error("Código inválido"); return vez; });
  await assert.rejects(trava.rodar(), /Código inválido/);
  assert.equal(trava.ocupado, false);
  assert.equal(await trava.rodar(), 2);
});
