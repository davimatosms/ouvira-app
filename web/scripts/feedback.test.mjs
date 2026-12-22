import { test } from "node:test";
import assert from "node:assert/strict";
import { ESPERA_PERGUNTA_MS, nomeDaTela, podeAbrirSozinha, reservarPergunta, telaDoFeedback } from "../lib/feedback.ts";

test("cada tela tem a sua pergunta e uma chave fixa", () => {
  for (const [rota, de, context] of [
    ["/app/", "da lista de reuniões", "/app/"],
    ["/app", "da lista de reuniões", "/app/"],
    ["/app/reuniao/", "desta reunião", "/app/reuniao/"],
    ["/app/agenda/", "da Agenda", "/app/agenda/"],
    ["/app/tarefas", "das Tarefas", "/app/tarefas/"],
    ["/app/perguntar/", "do Perguntar", "/app/perguntar/"],
    ["/app/planos/", "dos Planos", "/app/planos/"],
    ["/app/conta/", "da sua conta", "/app/conta/"],
    ["/app/integracoes/", "das Integrações", "/app/integracoes/"],
    ["/app/nova-tela/", "do Ouvira", "app"],
    ["/app/reuniao/segredo/", "do Ouvira", "app"],
  ]) {
    const t = telaDoFeedback(rota);
    assert.equal(t.pergunta, `O que você está achando ${de}?`);
    assert.equal(t.context, context);
  }
});

test("nome da tela no painel, inclusive de contextos antigos", () => {
  assert.equal(nomeDaTela("/app/agenda/"), "Agenda");
  assert.equal(nomeDaTela("extensao 0.3.0 · meet"), "Extensão 0.3.0 · meet");
  assert.equal(nomeDaTela("meeting"), "meeting");
  assert.equal(nomeDaTela(null), "Sem tela");
});

const livre = { esperouMs: ESPERA_PERGUNTA_MS, tocando: false, digitando: false, modalAberto: false, abaVisivel: true };

test("só abre sozinha depois da espera e com a pessoa parada", () => {
  assert.equal(podeAbrirSozinha(livre), true);
  for (const ocupado of [{ esperouMs: ESPERA_PERGUNTA_MS - 1 }, { tocando: true }, { digitando: true }, { modalAberto: true }, { abaVisivel: false }]) {
    assert.equal(podeAbrirSozinha({ ...livre, ...ocupado }), false, JSON.stringify(ocupado));
  }
});

test("o servidor decide, e qualquer falha vira não abrir", async () => {
  const sim = async () => true;
  const nao = async () => false;
  const falha = async () => { throw new Error("rede"); };
  assert.equal(await reservarPergunta(nao, sim), true);
  assert.equal(await reservarPergunta(nao, nao), false);
  assert.equal(await reservarPergunta(nao, falha), false);
  assert.equal(await reservarPergunta(falha, sim), false);
});

test("durante uma gravação não gasta a única abertura", async () => {
  let pediu = 0;
  assert.equal(await reservarPergunta(async () => true, async () => { pediu++; return true; }), false);
  assert.equal(pediu, 0);
});
