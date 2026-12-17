// #471: quem o Meet mostra falando vira a linha do tempo que vai junto com o áudio (#470).
import { test } from "node:test";
import assert from "node:assert/strict";
import { CHAVE_FALANTES, LinhaDoTempo, MAX_TRECHOS, limparNome, quemFala } from "../src/falantes";
import { CHAVE_FALANTES as CHAVE_ENVIO, corpoFalantes, turnosValidos } from "../src/turnos";
import { LiveUploader } from "../src/live";

test("o content script e o background usam a mesma chave", () => {
  assert.equal(CHAVE_FALANTES, CHAVE_ENVIO);
});

test("o nome sai sem o (Você) do próprio bloco; 'Você' sozinho não vale", () => {
  assert.equal(limparNome("Ana Souza"), "Ana Souza");
  assert.equal(limparNome("Davi Matos (You)"), "Davi Matos");
  assert.equal(limparNome("Davi Matos (você)"), "Davi Matos");
  assert.equal(limparNome("  Bia\nApresentando"), "Bia");
  assert.equal(limparNome("You"), null);
  assert.equal(limparNome("Você"), null);
  assert.equal(limparNome(""), null);
  assert.equal(limparNome(null), null);
  assert.equal(limparNome("x".repeat(201)), null);
});

/** Bloco de vídeo falso do Meet: só o que o quemFala lê. */
const bloco = (o: { nome?: string; texto?: string; falando: boolean }) => ({
  innerText: o.texto ?? "",
  getAttribute: () => null,
  querySelector: (s: string) => {
    if (s === "[data-self-name]") return o.nome === undefined ? null : { getAttribute: () => o.nome!, querySelector: () => null };
    return o.falando ? { getAttribute: () => null, querySelector: () => null } : null;
  },
});
const pagina = (blocos: ReturnType<typeof bloco>[]) => ({
  querySelectorAll: (s: string) => (s === "[data-participant-id]" ? blocos : []),
});

test("quem fala: só os blocos com o indicador ligado, sem repetir nome", () => {
  const p = pagina([
    bloco({ nome: "Ana", falando: true }),
    bloco({ nome: "Bruno", falando: false }),
    bloco({ texto: "Carla\nmicrofone desligado", falando: true }),
    bloco({ nome: "Ana", falando: true }), // o mesmo nome em dois blocos (tela apresentada)
    bloco({ nome: "Davi (You)", falando: true }),
  ]);
  assert.deepEqual(quemFala(p), ["Ana", "Carla", "Davi"]);
  assert.deepEqual(quemFala(pagina([])), []);
});

test("um nome que some por mais de 1 s fecha o trecho; voltar abre outro", () => {
  const l = new LinhaDoTempo();
  for (let ms = 0; ms <= 3000; ms += 250) l.marcar(["Ana"], ms);
  for (let ms = 3250; ms <= 4500; ms += 250) l.marcar([], ms);
  l.marcar(["Ana"], 6000);
  l.marcar(["Ana"], 7000);
  l.fechar();
  assert.deepEqual(l.turnos(), [
    { name: "Ana", startMs: 0, endMs: 3000 },
    { name: "Ana", startMs: 6000, endMs: 7000 },
  ]);
});

test("duas pessoas ao mesmo tempo viram dois trechos; os abertos aparecem até o último momento visto", () => {
  const l = new LinhaDoTempo();
  l.marcar(["Ana", "Bruno"], 1000);
  l.marcar(["Ana"], 1500);
  l.marcar(["Ana"], 2000);
  assert.deepEqual(l.turnos(), [
    { name: "Ana", startMs: 1000, endMs: 2000 },
    { name: "Bruno", startMs: 1000, endMs: 1250 }, // visto uma vez: dura o mínimo
  ]);
});

test("a pausa fecha os trechos; depois dela o tempo segue o do áudio", () => {
  const l = new LinhaDoTempo();
  l.marcar(["Ana"], 1000);
  l.marcar(["Ana"], 1800);
  l.fechar(); // pausou em 1800 ms de áudio
  l.marcar(["Ana"], 1900); // voltou: 100 ms depois, no tempo do áudio
  l.marcar(["Ana"], 2500);
  l.fechar();
  assert.deepEqual(l.turnos().map((t) => [t.startMs, t.endMs]), [[1000, 1800], [1900, 2500]]);
});

test("página recarregada no meio: segue dos trechos guardados", () => {
  const l = new LinhaDoTempo([{ name: "Ana", startMs: 0, endMs: 900 }]);
  l.marcar(["Bruno"], 5000);
  l.marcar(["Bruno"], 6000);
  assert.deepEqual(l.turnos().map((t) => t.name), ["Ana", "Bruno"]);
});

test("guarda no máximo o limite da API, ficando com os mais recentes", () => {
  const l = new LinhaDoTempo();
  for (let i = 0; i < MAX_TRECHOS + 10; i++) { l.marcar([`P${i}`], i * 10_000); l.fechar(); }
  const t = l.turnos();
  assert.equal(t.length, MAX_TRECHOS);
  assert.equal(t[0].name, "P10");
});

test("só trechos bem formados vão para a API", () => {
  assert.deepEqual(turnosValidos(undefined), []);
  assert.deepEqual(turnosValidos("lixo"), []);
  assert.deepEqual(turnosValidos([
    { name: " Ana ", startMs: 0, endMs: 1000.4 },
    { name: "", startMs: 0, endMs: 10 },
    { name: "Bia", startMs: 50, endMs: 50 },
    { name: "Caio", startMs: -1, endMs: 10 },
    { name: "x".repeat(201), startMs: 0, endMs: 10 },
    null,
  ]), [{ name: "Ana", startMs: 0, endMs: 1000 }]);
  assert.equal(corpoFalantes([]), null);
  assert.equal(corpoFalantes(undefined), null);
  assert.equal(corpoFalantes([{ name: "Ana", startMs: 0, endMs: 1 }]), '{"turns":[{"name":"Ana","startMs":0,"endMs":1}]}');
});

/** API falsa mínima do ao vivo: abre, aceita trechos e guarda o pedido do /live/stop. */
function apiAoVivo() {
  const stop: { headers?: Record<string, string>; body?: string }[] = [];
  const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
  const fetch = async (input: string | URL | Request, init?: RequestInit) => {
    const url = String(input);
    if (url.endsWith("/api/meetings/live")) return json(201, { id: 7, status: "LIVE", nextSeq: 0 });
    if (url.endsWith("/live/stop")) {
      stop.push({ headers: init?.headers as Record<string, string>, body: init?.body as string | undefined });
      return json(201, { id: 7, status: "QUEUED" });
    }
    return json(202, { id: 7, status: "LIVE", nextSeq: 0 });
  };
  return { stop, deps: { apiUrl: "http://api", token: "t", fetch: fetch as typeof globalThis.fetch, sleep: async () => {}, now: () => 0 } };
}

test("ao vivo: quem falou vai no corpo do /live/stop, em JSON", async () => {
  const { stop, deps } = apiAoVivo();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  await up.finish(5_000, [{ name: "Ana", startMs: 0, endMs: 1000 }]);
  assert.equal(stop[0].headers?.["Content-Type"], "application/json");
  assert.equal(stop[0].headers?.Authorization, "Bearer t");
  assert.deepEqual(JSON.parse(stop[0].body!), { turns: [{ name: "Ana", startMs: 0, endMs: 1000 }] });
});

test("ao vivo sem ninguém falando: o /live/stop sai como antes, sem corpo", async () => {
  const { stop, deps } = apiAoVivo();
  const up = (await LiveUploader.start(deps, "Daily"))!;
  await up.finish(5_000, []);
  assert.equal(stop[0].body, undefined);
  assert.equal(stop[0].headers?.["Content-Type"], undefined);
});
