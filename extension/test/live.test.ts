// Testes do envio ao vivo (#141) contra uma API falsa que segue o contrato do LiveMeetingController.
// Rodar: npm test (node --test com remoção de tipos, sem dependência nova).
import { test } from "node:test";
import assert from "node:assert/strict";
import { LiveUploader } from "../src/live.ts";

interface Opts { plano?: "pago" | "gratis"; cair?: (n: number, url: string) => boolean }

/** API falsa: guarda os trechos na ordem, ignora seq repetido e responde 409 quando o seq pula. */
function api(o: Opts = {}) {
  const s = { status: "LIVE", lastSeq: -1, recebidos: [] as string[], parou: false, chamadas: 0, aberturas: [] as unknown[] };
  const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const fetch = async (input: string | URL | Request, init?: RequestInit): Promise<Response> => {
    const url = String(input);
    const n = ++s.chamadas;
    if (o.cair?.(n, url)) throw new TypeError("Failed to fetch");
    const method = init?.method ?? "GET";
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
      s.lastSeq = seq;
      return json(202, { id: 7, status: "LIVE", nextSeq: seq + 1 });
    }
    if (url.endsWith("/live/stop")) {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      s.status = "QUEUED"; s.parou = true;
      return json(201, { id: 7, status: "QUEUED", queuePosition: 1, etaText: "" });
    }
    if (url.endsWith("/live")) {
      if (s.status !== "LIVE") return json(409, { message: "Esta reunião não está ao vivo." });
      return json(200, { id: 7, status: "LIVE", nextSeq: s.lastSeq + 1 });
    }
    return json(404, {});
  };
  return { s, deps: { apiUrl: "http://api", token: "t", fetch: fetch as typeof globalThis.fetch, sleep: async () => {} } };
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
