// #251: lista de microfones, escolha guardada e volta pro padrão quando o microfone some.
import { test } from "node:test";
import assert from "node:assert/strict";
import { abrirMicrofone, conferirEscolha, listaConfiavel, opcoesMicrofone, restricoesMicrofone, type Dispositivo } from "../src/microfone";

const mic = (deviceId: string, label: string): Dispositivo => ({ kind: "audioinput", deviceId, label });
const lista: Dispositivo[] = [
  mic("default", "Padrão - Headset USB"),
  mic("communications", "Comunicação - Headset USB"),
  mic("usb1", "Headset USB"),
  { kind: "audiooutput", deviceId: "alto", label: "Alto-falantes" },
  { kind: "videoinput", deviceId: "cam", label: "Câmera" },
  mic("int2", "Microfone interno"),
  mic("usb1", "Headset USB"),
];

test("lista só microfones, com o padrão do sistema primeiro e sem repetir", () => {
  assert.deepEqual(opcoesMicrofone(lista), [
    { id: "", nome: "Padrão do sistema" },
    { id: "usb1", nome: "Headset USB" },
    { id: "int2", nome: "Microfone interno" },
  ]);
});

test("microfone sem nome ganha um nome numerado", () => {
  assert.deepEqual(opcoesMicrofone([mic("a", ""), mic("b", "  ")]).map((o) => o.nome), ["Padrão do sistema", "Microfone 1", "Microfone 2"]);
});

test("escolha guardada que ainda existe continua valendo", () => {
  assert.deepEqual(conferirEscolha("int2", opcoesMicrofone(lista)), { id: "int2", sumiu: false });
});

test("microfone guardado que sumiu volta pro padrão e avisa", () => {
  assert.deepEqual(conferirEscolha("usb-velho", opcoesMicrofone(lista)), { id: "", sumiu: true });
});

test("sem escolha (ou valor estranho) é o padrão, sem aviso", () => {
  const op = opcoesMicrofone(lista);
  assert.deepEqual(conferirEscolha(undefined, op), { id: "", sumiu: false });
  assert.deepEqual(conferirEscolha(42, op), { id: "", sumiu: false });
});

test("sem a permissão, a lista vem sem nomes e não serve para dizer que o microfone sumiu", () => {
  const semPermissao = [mic("", ""), { kind: "audiooutput", deviceId: "", label: "" }];
  assert.equal(listaConfiavel(semPermissao), false);
  assert.equal(listaConfiavel(lista), true);
  assert.deepEqual(conferirEscolha("usb1", opcoesMicrofone(semPermissao), false), { id: "usb1", sumiu: false });
});

test("restrições pedem exatamente o microfone escolhido; o padrão não leva deviceId", () => {
  assert.deepEqual(restricoesMicrofone("usb1"), { echoCancellation: true, noiseSuppression: true, deviceId: { exact: "usb1" } });
  assert.deepEqual(restricoesMicrofone(""), { echoCancellation: true, noiseSuppression: true });
  assert.deepEqual(restricoesMicrofone(undefined), { echoCancellation: true, noiseSuppression: true });
});

test("abre o microfone escolhido quando ele existe", async () => {
  const pedidos: MediaStreamConstraints[] = [];
  const r = await abrirMicrofone("usb1", async (c) => { pedidos.push(c); return "stream-usb"; });
  assert.deepEqual(r, { stream: "stream-usb", caiuNoPadrao: false });
  assert.equal(pedidos.length, 1);
});

test("microfone sumido no meio do caminho: grava com o padrão, sem erro", async () => {
  const pedidos: MediaStreamConstraints[] = [];
  const r = await abrirMicrofone("usb1", async (c) => {
    pedidos.push(c);
    if ((c.audio as MediaTrackConstraints).deviceId) throw Object.assign(new Error("x"), { name: "OverconstrainedError" });
    return "stream-padrao";
  });
  assert.deepEqual(r, { stream: "stream-padrao", caiuNoPadrao: true });
  assert.deepEqual(pedidos[1], { audio: { echoCancellation: true, noiseSuppression: true } });
});

test("sem permissão do microfone não tenta de novo com o padrão", async () => {
  let n = 0;
  await assert.rejects(abrirMicrofone("usb1", async () => { n++; throw Object.assign(new Error("x"), { name: "NotAllowedError" }); }));
  assert.equal(n, 1);
});

test("sem escolha abre direto o padrão", async () => {
  const r = await abrirMicrofone(undefined, async () => "stream-padrao");
  assert.deepEqual(r, { stream: "stream-padrao", caiuNoPadrao: false });
});
