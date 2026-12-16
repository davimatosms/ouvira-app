// #252: estados da reunião enviada (Processando…, Pronta, Falhou), link do botão e consulta a cada 10 s.
import { test } from "node:test";
import assert from "node:assert/strict";
import { Acompanhamento, CONSULTAR_A_CADA_MS, estadoDaReuniao, linkDaReuniao, type EstadoReuniao, type Relogio } from "../src/pronta";

test("os três estados em PT-BR; só Pronta e Falhou são finais", () => {
  assert.deepEqual(estadoDaReuniao("DONE"), { fase: "pronta", texto: "Pronta", final: true });
  assert.deepEqual(estadoDaReuniao("FAILED"), { fase: "falhou", texto: "Falhou", final: true });
  for (const s of ["QUEUED", "LIVE", "PROCESSING", undefined, "OUTRO"]) {
    assert.deepEqual(estadoDaReuniao(s), { fase: "processando", texto: "Processando…", final: false });
  }
});

test("botão Abrir no Ouvira leva para /app/reuniao/?id= da reunião", () => {
  assert.equal(linkDaReuniao("https://ouvira.app/", "a1b2-c3"), "https://ouvira.app/app/reuniao/?id=a1b2-c3");
  assert.equal(linkDaReuniao("https://ouvira.app", "x y"), "https://ouvira.app/app/reuniao/?id=x%20y");
});

/** Relógio de mentira: guarda o próximo passo para o teste rodar na mão. */
function relogioFalso() {
  const fila: { fn: () => void; ms: number }[] = [];
  const r: Relogio & { fila: typeof fila } = {
    fila,
    agendar: (fn, ms) => { const t = { fn, ms }; fila.push(t); return t; },
    cancelar: (t) => { const i = fila.indexOf(t as (typeof fila)[number]); if (i >= 0) fila.splice(i, 1); },
  };
  return r;
}
const esperar = () => new Promise((ok) => setImmediate(ok));

test("consulta na hora e a cada 10 s até ficar pronta, depois para", async () => {
  const respostas = ["PROCESSING", "PROCESSING", "DONE"];
  const vistos: EstadoReuniao[] = [];
  const consultas: string[] = [];
  const rel = relogioFalso();
  const a = new Acompanhamento(async (id) => { consultas.push(id); return respostas.shift()!; }, (e) => vistos.push(e), rel);
  a.iniciar("r1");
  await esperar();
  assert.equal(rel.fila.length, 1);
  assert.equal(rel.fila[0]!.ms, CONSULTAR_A_CADA_MS);
  rel.fila.shift()!.fn(); await esperar();
  rel.fila.shift()!.fn(); await esperar();
  assert.deepEqual(vistos.map((e) => e.texto), ["Processando…", "Processando…", "Pronta"]);
  assert.deepEqual(consultas, ["r1", "r1", "r1"]);
  assert.equal(rel.fila.length, 0, "não agenda mais nada depois de Pronta");
});

test("Falhou também encerra as consultas", async () => {
  const rel = relogioFalso();
  const vistos: string[] = [];
  new Acompanhamento(async () => "FAILED", (e) => vistos.push(e.texto), rel).iniciar("r2");
  await esperar();
  assert.deepEqual(vistos, ["Falhou"]);
  assert.equal(rel.fila.length, 0);
});

test("consulta que falha não muda a tela e tenta de novo depois", async () => {
  const rel = relogioFalso();
  const vistos: string[] = [];
  let n = 0;
  new Acompanhamento(async () => { if (n++ === 0) throw new Error("rede"); return "DONE"; }, (e) => vistos.push(e.texto), rel).iniciar("r3");
  await esperar();
  assert.deepEqual(vistos, []);
  rel.fila.shift()!.fn(); await esperar();
  assert.deepEqual(vistos, ["Pronta"]);
});

test("parar (popup trocou de tela) cancela a próxima consulta e ignora a resposta atrasada", async () => {
  const rel = relogioFalso();
  const vistos: string[] = [];
  let soltar!: (s: string) => void;
  const a = new Acompanhamento(() => new Promise<string>((ok) => (soltar = ok)), (e) => vistos.push(e.texto), rel);
  a.iniciar("r4");
  a.parar();
  soltar("DONE");
  await esperar();
  assert.deepEqual(vistos, []);
  assert.equal(rel.fila.length, 0);
});
