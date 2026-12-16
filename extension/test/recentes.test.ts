// #196: a lista das últimas reuniões no popup.
import { test } from "node:test";
import assert from "node:assert/strict";
import {
  aplicarChegadaDaLista, escHtml, gravarLiberado, htmlBlocoRecentes, montarRecentes, podeEscreverPronto, quando, recentesDemo,
  type ReuniaoResumo,
} from "../src/recentes";

const agora = new Date(2026, 11, 15, 18, 0);
const em = (d: number, h: number, m = 0) => new Date(2026, 11, d, h, m).toISOString();
const lista: ReuniaoResumo[] = [
  { id: "3f2b8c1e-0000-4000-8000-000000000001", title: "Daily", createdAt: em(15, 9, 30), status: "PROCESSING" },
  { id: "3f2b8c1e-0000-4000-8000-000000000002", title: "1:1", createdAt: em(14, 16), status: "DONE" },
  { id: "3f2b8c1e-0000-4000-8000-000000000003", title: "  ", createdAt: em(12, 10), status: "FAILED" },
  { id: "3f2b8c1e-0000-4000-8000-000000000004", title: "Antiga", createdAt: em(1, 10), status: "DONE" },
];

test("só as 3 primeiras, com status em PT-BR e link para o app", () => {
  const r = montarRecentes(lista, "https://app.teste/", agora);
  assert.equal(r.length, 3);
  assert.deepEqual(r.map((x) => x.status), ["Processando", "Pronta", "Erro"]);
  assert.deepEqual(r.map((x) => x.tom), ["andamento", "ok", "erro"]);
  assert.equal(r[0]!.href, "https://app.teste/app/reuniao/?id=3f2b8c1e-0000-4000-8000-000000000001");
  assert.equal(r[2]!.titulo, "Reunião sem título");
});

test("fila e status desconhecido viram andamento", () => {
  const r = montarRecentes([{ ...lista[0]!, status: "QUEUED" }, { ...lista[0]!, status: "NOVO" }], "https://app.teste", agora);
  assert.deepEqual(r.map((x) => x.status), ["Na fila", "Processando"]);
});

test("data: hoje, ontem ou dia/mês, sempre com a hora", () => {
  assert.equal(quando(em(15, 9, 30), agora), "Hoje, 09:30");
  assert.equal(quando(em(14, 16), agora), "Ontem, 16:00");
  assert.equal(quando(em(12, 10), agora), "12/12, 10:00");
  assert.equal(quando("lixo", agora), "");
});

test("lista vazia não mostra nada; o demo tem 3 exemplos", () => {
  assert.deepEqual(montarRecentes([], "https://app.teste"), []);
  assert.equal(montarRecentes(recentesDemo(agora), "https://app.teste", agora).length, 3);
});

test("LIVE aparece como Ao vivo, como no site", () => {
  const r = montarRecentes([{ ...lista[0]!, status: "LIVE" }], "https://app.teste", agora);
  assert.equal(r[0]!.status, "Ao vivo");
  assert.equal(r[0]!.tom, "andamento");
});

test("lista chegando depois de Já avisei mantém Gravar habilitado e o checkbox marcado", () => {
  const dom = { avisei: { checked: true }, gravar: { disabled: false }, bloco: { innerHTML: "" } };
  const efeito = aplicarChegadaDaLista(
    { tela: "consent", avisei: true, bloco: "" },
    { marcaAntes: "ana", marcaAgora: "ana", sessaoExpirada: false, html: "<ul>Daily</ul>" },
  );
  if (efeito.repintar) {
    dom.avisei.checked = false;
    dom.gravar.disabled = true;
  }
  assert.equal(efeito.repintar, false);
  assert.equal(efeito.atualizarBloco, false);
  assert.equal(efeito.estado.bloco, "");
  assert.equal(efeito.estado.tela, "consent");
  assert.equal(efeito.estado.avisei, true);
  assert.equal(dom.avisei.checked, true);
  assert.equal(dom.gravar.disabled, false);
  assert.equal(gravarLiberado({ tela: "consent", avisei: dom.avisei.checked, bloco: "" }), true);
});

test("resposta de outra conta é descartada e 401 não pinta a tela de gravar", () => {
  const pronto = { tela: "pronto" as const, avisei: false, bloco: "" };
  const expirou = aplicarChegadaDaLista(pronto, {
    marcaAntes: "ana", marcaAgora: null, sessaoExpirada: true, html: "<ul>Ana</ul>",
  });
  assert.equal(expirou.repintar, false);
  assert.equal(expirou.atualizarBloco, false);
  assert.equal(expirou.estado.bloco, "");
  assert.equal(podeEscreverPronto("outra", false), false);

  const outra = aplicarChegadaDaLista(pronto, {
    marcaAntes: "ana", marcaAgora: "bia", sessaoExpirada: false, html: "<ul>Ana</ul>",
  });
  assert.equal(outra.repintar, false);
  assert.equal(outra.atualizarBloco, false);
  assert.equal(outra.estado.bloco, "");

  const mesma = aplicarChegadaDaLista(pronto, {
    marcaAntes: "ana", marcaAgora: "ana", sessaoExpirada: false, html: "<ul>Ana</ul>",
  });
  assert.equal(mesma.repintar, false);
  assert.equal(mesma.atualizarBloco, true);
  assert.equal(mesma.estado.bloco, "<ul>Ana</ul>");
  assert.equal(mesma.estado.avisei, false);
  assert.equal(podeEscreverPronto("pronto", true), true);
});

test("o html da lista escapa título, data e status", () => {
  const html = htmlBlocoRecentes([{
    titulo: `A & B <"'`, quando: "Hoje, 09:30", status: "Ao vivo", tom: "andamento",
    href: "https://app.teste/app/reuniao/?id=1&x=2",
  }]);
  assert.equal(html.includes(`A & B <"'`), false);
  assert.match(html, /A &amp; B &lt;&quot;&#39;/);
  assert.match(html, /id=1&amp;x=2/);
  assert.equal(escHtml(`<>"'&`), "&lt;&gt;&quot;&#39;&amp;");
  assert.equal(htmlBlocoRecentes([]), "");
});
