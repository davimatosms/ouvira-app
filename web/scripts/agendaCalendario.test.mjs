import { test } from "node:test";
import assert from "node:assert/strict";

process.env.TZ = "America/Sao_Paulo";
const { blocosDoDia, chaveDia, horasDaSemana, juntarReunioes, lidaAte, mudaMes, porDia, semanaDe, semanasDoMes } = await import("../lib/agendaCalendario.ts");

const local = (d, h = 0, m = 0, mes = 12, ano = 2026) => new Date(ano, mes - 1, d, h, m).toISOString();
const evento = (id, ini, fim, extra = {}) => ({
  id, title: id, startsAt: ini, endsAt: fim, platformLabel: "Google Meet", autoJoin: null, willJoin: true, supported: true,
  sessionId: null, botStatus: null, botDetail: null, meetingId: null, seriesId: null, seriesAutoJoin: null, ...extra,
});
const sessao = (id, title, ini, status, extra = {}) => ({ id, title, startsAt: ini, status, detail: null, meetingId: null, manual: false, platformLabel: "Google Meet", ...extra });

test("a grade do mês tem 4, 5 ou 6 semanas, de domingo a sábado", () => {
  assert.equal(semanasDoMes(new Date(2026, 1, 10)).length, 4); // fevereiro de 2026 começa no domingo
  assert.equal(semanasDoMes(new Date(2026, 11, 16)).length, 5);
  const agosto = semanasDoMes(new Date(2026, 7, 5)); // começa no sábado
  assert.equal(agosto.length, 6);
  assert.equal(chaveDia(agosto[0][0]), "2026-07-26");
  assert.equal(chaveDia(agosto[5][6]), "2026-09-05");
});

test("a semana atravessa a virada do ano", () => {
  assert.deepEqual(semanaDe(new Date(2026, 11, 31)).map(chaveDia), ["2026-12-27", "2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02"]);
});

test("mudar de mês cai em hoje ou no dia 1º, sem pular mês curto", () => {
  const hoje = new Date(2026, 11, 16, 14, 20);
  assert.equal(chaveDia(mudaMes(new Date(2027, 0, 31), 1, hoje)), "2027-02-01");
  assert.equal(chaveDia(mudaMes(new Date(2027, 0, 5), -1, hoje)), "2026-12-16");
});

test("o dia é o do fuso da pessoa, não o do UTC", () => {
  const itens = juntarReunioes([evento("noite", "2026-12-17T01:00:00Z", "2026-12-17T02:00:00Z")], []); // 22h do dia 16 em São Paulo
  assert.deepEqual([...porDia(itens).keys()], ["2026-12-16"]);
});

test("reunião que passa da meia-noite aparece nos dois dias; a que acaba às 00:00, só no primeiro", () => {
  const itens = juntarReunioes([evento("vira", local(31, 23, 30), local(1, 0, 30, 1, 2027)), evento("justa", local(16, 23), local(17, 0))], []);
  assert.deepEqual([...porDia(itens).keys()], ["2026-12-16", "2026-12-31", "2027-01-01"]);
  const [b] = blocosDoDia(new Date(2027, 0, 1), porDia(itens).get("2027-01-01"));
  assert.equal(b.topo, 0);
});

test("junta evento e robô sem repetir a mesma reunião", () => {
  const ini = local(16, 14);
  const itens = juntarReunioes(
    [evento("Revisão", ini, local(16, 15), { sessionId: "s1", botStatus: "GRAVANDO" })],
    [sessao("s1", "Revisão", ini, "GRAVANDO"), sessao("s0", "Revisão", ini, "CANCELADO"), sessao("p", "Daily", local(16, 9), "CONCLUIDO", { meetingId: "m1" })],
  );
  assert.deepEqual(itens.map((i) => i.chave), ["s-p", "ev-Revisão"]);
  assert.equal(itens[1].tipo, "gravando");
  assert.equal(itens[1].sessaoAberta, "s1");
  assert.equal(itens[0].meetingId, "m1");
});

test("robô tirado pela pessoa aparece como cancelado na reunião da agenda", () => {
  const ini = local(16, 16);
  const s = sessao("s1", "Cliente", ini, "CANCELADO", { detail: "Você tirou o robô desta reunião." });
  const [it, ...resto] = juntarReunioes([evento("Cliente", ini, local(16, 17), { willJoin: false, autoJoin: false })], [s]);
  assert.equal(resto.length, 0);
  assert.equal(it.status, "CANCELADO");
  assert.equal(it.detalhe, "Você tirou o robô desta reunião.");
  assert.equal(it.sessaoAberta, null);
  // religou "Ouvira entra": volta a valer o evento
  assert.equal(juntarReunioes([evento("Cliente", ini, local(16, 17))], [s])[0].status, null);
});

test("tentativas canceladas da mesma reunião passada viram uma só, e somem se o robô entrou", () => {
  const ini = local(10, 9);
  assert.equal(juntarReunioes([], [sessao("a", "D", ini, "CANCELADO"), sessao("b", "D", ini, "CANCELADO")]).length, 1);
  assert.deepEqual(juntarReunioes([], [sessao("a", "D", ini, "CANCELADO"), sessao("b", "D", ini, "CONCLUIDO")]).map((i) => i.chave), ["s-b"]);
});

test("sem suporte, regra e escolha viram o tipo certo", () => {
  const f = (extra) => juntarReunioes([evento("e", local(17, 9), local(17, 10), extra)], [])[0].tipo;
  assert.equal(f({ supported: false, willJoin: false }), "zoom");
  assert.equal(f({ willJoin: false }), "nao");
  assert.equal(f({}), "entra");
  assert.equal(f({ botStatus: "LIMITE" }), "vaga");
});

test("agenda lida até a menor data das conectadas; sem data da API, não inventa", () => {
  const c = (connected, syncedUntil, needsReconnect = false) => ({ connected, syncedUntil, needsReconnect });
  assert.equal(lidaAte([]), null);
  assert.equal(lidaAte([c(true, null)]), null);
  assert.equal(lidaAte([c(true, undefined)]), null);
  assert.equal(chaveDia(lidaAte([c(true, local(30, 12)), c(true, local(28, 12)), c(false, null)])), "2026-12-28");
});

test("reuniões ao mesmo tempo ficam lado a lado e as horas da semana crescem quando precisa", () => {
  const itens = juntarReunioes([evento("a", local(16, 9), local(16, 11)), evento("b", local(16, 10), local(16, 12)), evento("c", local(16, 11), local(16, 12)), evento("d", local(16, 13), local(16, 14))], []);
  const blocos = blocosDoDia(new Date(2026, 11, 16), itens);
  assert.deepEqual(blocos.map((b) => [b.item.titulo, b.coluna, b.colunas]), [["a", 0, 2], ["b", 1, 2], ["c", 0, 2], ["d", 0, 1]]);
  assert.deepEqual(horasDaSemana(blocos), [8, 19]);
  const cedo = blocosDoDia(new Date(2026, 11, 16), juntarReunioes([evento("x", local(16, 6, 30), local(16, 7)), evento("y", local(16, 23, 45), local(17, 0))], []));
  assert.deepEqual(horasDaSemana(cedo), [6, 24]);
});
