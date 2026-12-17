// Testes do envio ao vivo (#141) contra uma API falsa que segue o contrato do LiveMeetingController.
// Rodar: npm test (node --test com remoção de tipos, sem dependência nova).
import { test } from "node:test";
import assert from "node:assert/strict";
import { LiveUploader, MSG_ABANDONADA, enviarInteira } from "../src/live.ts";

interface Opts { plano?: "pago" | "gratis"; cair?: (n: number, url: string) => boolean }

/** API falsa: guarda os trechos na ordem, ignora seq repetido e responde 409 quando o seq pula. */
function api(o: Opts = {}) {
  // agora/contato: relógio falso para a regra do servidor de fechar a reunião após 15 min sem sinal (#180).
  const s = { status: "LIVE", lastSeq: -1, recebidos: [] as string[], parou: false, chamadas: 0,
    agora: 0, contato: 0, pings: 0, apagada: false, aberturas: [] as unknown[] };
  const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const fetch = async (input: string | URL | Request, init?: RequestInit): Promise<Response> => {
    const url = String(input);
    const n = ++s.chamadas;
    if (o.cair?.(n, url)) throw new TypeError("Failed to fetch");
    const method = init?.method ?? "GET";
    if (s.status === "LIVE" && s.agora - s.contato > 15 * 60_000) { s.status = "QUEUED"; } // LiveCleanupJob
    if (url.endsWith("/api/meetings/live") && method === "POST") {
      s.aberturas.push(JSON.parse(String(init?.body ?? "{}")));
      return o.plano === "gratis" ? json(402, { message: "Notas ao vivo são dos planos pagos." }) : json(201, { id: 7, status: "LIVE", nextSeq: 0 });
    }
    if (url.endsWith("/live/chunks")) {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      const form = init!.body as FormData;
      const seq = Number(form.get("seq"));
      if (seq <= s.lastSeq) return json(202, { id: 7, status: "LIVE", nextSeq: s.lastSeq + 1 });
      if (seq !== s.lastSeq + 1) return json(409, { message: `Trecho fora de ordem: a API espera o trecho ${s.lastSeq + 1}.` });
      s.recebidos.push(await (form.get("file") as Blob).text());
      s.lastSeq = seq; s.contato = s.agora;
      return json(202, { id: 7, status: "LIVE", nextSeq: seq + 1 });
    }
    if (url.endsWith("/live/stop")) {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      s.status = "QUEUED"; s.parou = true;
      return json(201, { id: 7, status: "QUEUED", queuePosition: 1, etaText: "" });
    }
    if (url.endsWith("/live/ping")) {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      s.pings++; s.contato = s.agora;
      return json(200, { id: 7, status: "LIVE", nextSeq: s.lastSeq + 1 });
    }
    if (url.endsWith("/live") && method === "DELETE") {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      s.status = "APAGADA"; s.apagada = true;
      return new Response(null, { status: 204 });
    }
    if (url.endsWith("/live")) {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      return json(200, { id: 7, status: "LIVE", nextSeq: s.lastSeq + 1 });
    }
    return json(404, {});
  };
  return { s, deps: { apiUrl: "http://api", token: "t", fetch: fetch as typeof globalThis.fetch, sleep: async () => {}, now: () => s.agora } };
}

const trechos = (n: number) => Array.from({ length: n }, (_, i) => new Blob([`t${i}`]));

test("um minuto em trechos de 5 s chega inteiro, em ordem, e vira job ao parar", async () => {
  const { s, deps } = api();
  const up = await LiveUploader.start(deps, "Daily");
  assert.ok(up);
  trechos(12).forEach((b, i) => up.push(b, i * 5000));
  const { id } = await up.finish(5_000);
  assert.equal(id, "7");
  assert.deepEqual(s.recebidos, trechos(12).map((_, i) => `t${i}`));
  assert.ok(s.parou);
});

test("rede caindo no meio: os trechos são reenviados sem buraco nem repetição", async () => {
  // Derruba 6 chamadas seguidas no meio dos envios.
  const { s, deps } = api({ cair: (n) => n >= 5 && n <= 10 });
  const up = (await LiveUploader.start(deps, "Daily"))!;
  trechos(12).forEach((b, i) => up.push(b, i * 5000));
  await up.finish(5_000);
  assert.deepEqual(s.recebidos, trechos(12).map((_, i) => `t${i}`));
  assert.equal(up.lost, null);
});

test("resposta perdida depois de salvar: o reenvio é ignorado pelo servidor e a fila anda", async () => {
  const { s, deps } = api();
  const original = deps.fetch;
  let derrubou = false;
  deps.fetch = (async (u: string, i?: RequestInit) => {
    const r = await original(u, i);
    if (!derrubou && String(u).endsWith("/live/chunks") && s.lastSeq === 2) { derrubou = true; throw new TypeError("Failed to fetch"); }
    return r;
  }) as typeof fetch;
  const up = (await LiveUploader.start(deps, "Daily"))!;
  trechos(6).forEach((b, i) => up.push(b, i * 5000));
  await up.finish(5_000);
  assert.deepEqual(s.recebidos, ["t0", "t1", "t2", "t3", "t4", "t5"]);
});

test("plano Grátis (402): não abre ao vivo, a extensão grava como antes", async () => {
  const { deps } = api({ plano: "gratis" });
  assert.equal(await LiveUploader.start(deps, "Daily"), null);
});

test("sem API (modo demo) ou sem login: não abre ao vivo", async () => {
  const { deps } = api();
  assert.equal(await LiveUploader.start({ ...deps, apiUrl: "" }, "x"), null);
  assert.equal(await LiveUploader.start({ ...deps, token: null }, "x"), null);
});

test("reunião parada no app web: avisa 'encerrada' e para de enviar", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  let perdido = "";
  up.onLost = (l) => { perdido = l.reason; };
  trechos(2).forEach((b, i) => up.push(b, i * 5000));
  await up.finish(5_000).catch(() => {}); // fecha a reunião como o app faria
  s.status = "QUEUED";
  const up2 = (await LiveUploader.start(deps, "Daily"))!;
  up2.onLost = (l) => { perdido = l.reason; };
  up2.push(new Blob(["x"]), 0);
  await assert.rejects(up2.finish(5_000));
  assert.equal(perdido, "encerrada");
  assert.equal(up2.lost?.reason, "encerrada");
});

test("401 (login expirado) para o ao vivo com erro, e a gravação segue para o envio inteiro", async () => {
  const { deps } = api();
  const original = deps.fetch;
  deps.fetch = (async (u: string, i?: RequestInit) =>
    String(u).endsWith("/live/chunks") ? new Response(JSON.stringify({ message: "Sessão expirada." }), { status: 401 }) : original(u, i)) as typeof fetch;
  const up = (await LiveUploader.start(deps, "Daily"))!;
  up.push(new Blob(["x"]), 0);
  await assert.rejects(up.finish(5_000), /Sessão expirada/);
  assert.equal(up.lost?.reason, "erro");
});

test("o tipo escolhido no popup vai na abertura da reunião ao vivo (#179)", async () => {
  const { s, deps } = api();
  await LiveUploader.start(deps, "Venda", "cliente");
  await LiveUploader.start(deps, "Sem tipo");
  assert.deepEqual(s.aberturas, [{ title: "Venda", type: "cliente" }, { title: "Sem tipo" }]);
});

/** Avança o relógio falso de 30 em 30 s, chamando keepAlive como o documento offscreen faz. */
async function pausa(s: { agora: number }, up: LiveUploader | null, ms: number) {
  for (let t = 0; t < ms; t += 30_000) { s.agora += 30_000; await up?.keepAlive(); }
}

/** Deixa a fila de envio andar (a API falsa responde na hora). */
const andar = () => new Promise((r) => setTimeout(r, 5));

test("pausa de 20 min: o ping segura a reunião aberta e a gravação continua depois de retomar", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  trechos(2).forEach((b, i) => up.push(b, i * 5000));
  await andar();
  await pausa(s, up, 20 * 60_000);
  assert.ok(s.pings >= 15, `pings: ${s.pings}`);
  assert.equal(s.status, "LIVE");
  trechos(4).slice(2).forEach((b, i) => up.push(b, 10_000 + i * 5000));
  await up.finish(5_000);
  assert.equal(up.lost, null);
  assert.deepEqual(s.recebidos, ["t0", "t1", "t2", "t3"]);
  assert.ok(s.parou);
});

test("sem o ping, a mesma pausa fecharia a reunião (o problema do #180)", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  up.push(new Blob(["t0"]), 0);
  await pausa(s, null, 20 * 60_000);
  up.push(new Blob(["t1"]), 5000);
  await assert.rejects(up.finish(5_000));
  assert.equal(up.lost?.reason, "abandonada"); // #430: fechada por abandono, não no app
  assert.equal(s.pings, 0);
});

test("#430: internet fora por 16 min: o servidor fecha por abandono e a gravação segue aqui", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  let perdido = "";
  up.onLost = (l) => { perdido = l.reason; };
  up.push(new Blob(["t0"]), 0);
  await andar();
  s.agora += 16 * 60_000; // internet fora: nenhum trecho nem ping chegou nesse tempo
  up.push(new Blob(["t1"]), 5000);
  await assert.rejects(up.finish(5_000), new RegExp(MSG_ABANDONADA.slice(0, 30)));
  assert.equal(perdido, "abandonada");
  assert.equal(up.lost?.message, MSG_ABANDONADA);
});

test("#430: parada no app logo depois de um trecho continua 'encerrada'", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  s.agora += 9 * 60_000; // sem contato por menos que o limite do abandono
  s.contato = s.agora;
  s.status = "QUEUED";
  up.push(new Blob(["t0"]), 0);
  await assert.rejects(up.finish(5_000));
  assert.equal(up.lost?.reason, "encerrada");
});

test("keepAlive não pinga quando um trecho chegou há menos de um minuto", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  s.agora += 50_000;
  up.push(new Blob(["t0"]), 0);
  await andar();
  s.agora += 30_000;
  await up.keepAlive();
  assert.equal(s.pings, 0);
  s.agora += 40_000;
  await up.keepAlive();
  assert.equal(s.pings, 1);
});

test("ping de reunião parada no app durante a pausa vira 'encerrada'", async () => {
  const { s, deps } = api();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  let perdido = "";
  up.onLost = (l) => { perdido = l.reason; };
  s.status = "QUEUED";
  await pausa(s, up, 2 * 60_000);
  assert.equal(perdido, "encerrada");
});

test("ao vivo falhou por erro: segue pingando e, depois do envio inteiro, discard apaga a parcial", async () => {
  const { s, deps } = api();
  const original = deps.fetch;
  deps.fetch = (async (u: string, i?: RequestInit) =>
    String(u).endsWith("/live/chunks") && s.lastSeq >= 0
      ? new Response(JSON.stringify({ message: "A gravação passou do limite de 500 MB." }), { status: 400 })
      : original(u, i)) as typeof fetch;
  const up = (await LiveUploader.start(deps, "Daily"))!;
  trechos(3).forEach((b, i) => up.push(b, i * 5000));
  await assert.rejects(up.finish(5_000), /limite/);
  assert.equal(up.lost?.reason, "erro");
  await pausa(s, up, 20 * 60_000); // gravação continua aqui; a parcial não pode virar reunião sozinha
  assert.equal(s.status, "LIVE");
  assert.equal(await up.discard(), true);
  assert.ok(s.apagada);
  await pausa(s, up, 2 * 60_000);
  assert.equal(s.status, "APAGADA"); // depois do discard não pinga mais
});

test("discard sem login (401) ou sem rede devolve falso e não lança", async () => {
  let modo: "401" | "sem-rede" = "401";
  const { deps } = api();
  const original = deps.fetch;
  deps.fetch = (async (u: string, i?: RequestInit) => {
    if (i?.method !== "DELETE") return original(u, i);
    if (modo === "sem-rede") throw new TypeError("Failed to fetch");
    return new Response(JSON.stringify({ message: "Sessão expirada." }), { status: 401 });
  }) as typeof fetch;
  const up = (await LiveUploader.start(deps, "Daily"))!;
  assert.equal(await up.discard(), false);
  modo = "sem-rede";
  assert.equal(await up.discard(), false);
});

test("envio inteiro falha, parcial segue viva; no 'Tentar de novo' a inteira sobe e a parcial é apagada", async () => {
  const { s, deps } = api();
  const original = deps.fetch;
  deps.fetch = (async (u: string, i?: RequestInit) =>
    String(u).endsWith("/live/chunks") && s.lastSeq >= 0
      ? new Response(JSON.stringify({ message: "A gravação passou do limite de 500 MB." }), { status: 400 })
      : original(u, i)) as typeof fetch;
  const up = (await LiveUploader.start(deps, "Daily"))!;
  trechos(2).forEach((b, i) => up.push(b, i * 5000));
  await assert.rejects(up.finish(5_000));
  let envios = 0;
  const subir = async () => { envios++; if (envios === 1) throw new Error("Não conseguimos falar com a Ouvira agora."); return { id: "99" }; };
  // 1ª tentativa: API fora. A parcial não pode sumir nem virar reunião sozinha enquanto a gravação espera.
  await assert.rejects(enviarInteira(subir, up, "t"));
  assert.equal(s.apagada, false);
  await pausa(s, up, 20 * 60_000);
  assert.equal(s.status, "LIVE");
  // "Tentar de novo": sobe e a parcial sai.
  assert.deepEqual(await enviarInteira(subir, up, "t"), { id: "99" });
  assert.ok(s.apagada);
});

test("enviarInteira sem ao vivo, ou com a parcial já encerrada no app, não apaga nada", async () => {
  const { s, deps } = api();
  assert.deepEqual(await enviarInteira(async () => ({ id: "1" }), null), { id: "1" });
  const up = (await LiveUploader.start(deps, "Daily"))!;
  s.status = "QUEUED";
  await pausa(s, up, 2 * 60_000); // ping vê 409 e marca 'encerrada'
  await enviarInteira(async () => ({ id: "2" }), up);
  assert.equal(s.apagada, false);
});

test("#202: depois de entrar de novo, o ping usa o token novo; com 401 não insiste no velho", async () => {
  const { s, deps } = api();
  const original = deps.fetch;
  const pingsCom: string[] = [];
  deps.token = "velho";
  deps.fetch = (async (u: string, i?: RequestInit) => {
    const auth = new Headers(i?.headers).get("Authorization") ?? "";
    if (String(u).endsWith("/live/ping")) {
      pingsCom.push(auth);
      if (auth !== "Bearer novo") return new Response(JSON.stringify({ message: "Sessão expirada." }), { status: 401 });
    }
    return original(u, i);
  }) as typeof fetch;
  const up = (await LiveUploader.start(deps, "Daily"))!;
  up.push(new Blob(["t0"]), 0);
  await andar();
  await pausa(s, up, 5 * 60_000); // sessão expirou: um 401 e para de pingar com o token velho
  assert.deepEqual(pingsCom, ["Bearer velho"]);
  up.trocarToken("novo"); // entrou de novo e clicou em "Tentar de novo"
  await pausa(s, up, 20 * 60_000);
  assert.ok(pingsCom.length > 10 && pingsCom.slice(1).every((a) => a === "Bearer novo"), pingsCom.join(","));
  assert.equal(s.status, "LIVE"); // a parcial continua aberta e pode ser apagada depois
  assert.equal(await up.discard(), true);
  assert.ok(s.apagada);
});
