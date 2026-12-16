import { test } from "node:test";
import assert from "node:assert/strict";
import { tempoLegenda, transcricaoSrt, transcricaoVtt } from "../lib/exportarReuniao.ts";

const FALANTES = [
  { label: "SPEAKER_01", name: "Marina" },
  { label: "SPEAKER_02", name: "SPEAKER_02" },
];

test("tempos com horas, minutos, segundos e milissegundos", () => {
  assert.equal(tempoLegenda(0, ","), "00:00:00,000");
  assert.equal(tempoLegenda(3723.4567, ","), "01:02:03,457");
  assert.equal(tempoLegenda(61.5, "."), "00:01:01.500");
  assert.equal(tempoLegenda(-3, "."), "00:00:00.000");
});

test("SRT numera em ordem de tempo e põe o nome dado ao falante", () => {
  const srt = transcricaoSrt({
    speakers: FALANTES,
    segments: [
      { speaker: "SPEAKER_02", startSec: 5, endSec: 8.25, text: "Pode ser na sexta." },
      { speaker: "SPEAKER_01", startSec: 0, endSec: 4.5, text: "Vamos marcar a entrega?" },
    ],
  });
  assert.equal(
    srt,
    "1\n00:00:00,000 --> 00:00:04,500\nMarina: Vamos marcar a entrega?\n\n" +
      "2\n00:00:05,000 --> 00:00:08,250\nFalante 2: Pode ser na sexta.\n",
  );
});

test("VTT começa com WEBVTT e usa ponto nos tempos", () => {
  const vtt = transcricaoVtt({
    speakers: FALANTES,
    segments: [{ speaker: "SPEAKER_01", startSec: 1, endSec: 2, text: "Oi --> tudo bem" }],
  });
  assert.ok(vtt.startsWith("WEBVTT\n\n"));
  assert.match(vtt, /00:00:01\.000 --> 00:00:02\.000\nMarina: Oi -> tudo bem\n$/);
});

test("trecho sem fim acaba no próximo, e o último ganha 2 s", () => {
  const srt = transcricaoSrt({
    speakers: FALANTES,
    segments: [
      { speaker: "SPEAKER_01", startSec: 10, endSec: 10, text: "Primeiro." },
      { speaker: "SPEAKER_02", startSec: 13, text: "Último." },
    ],
  });
  assert.match(srt, /00:00:10,000 --> 00:00:13,000\nMarina: Primeiro\./);
  assert.match(srt, /00:00:13,000 --> 00:00:15,000\nFalante 2: Último\./);
});

test("sem trechos, SRT vazio e VTT só com o cabeçalho", () => {
  assert.equal(transcricaoSrt({ segments: [] }), "");
  assert.equal(transcricaoVtt({}), "WEBVTT\n");
});
