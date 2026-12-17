// #185: no 429 do envio, esperar o Retry-After e tentar de novo, no máximo 3 vezes.
import { test } from "node:test";
import assert from "node:assert/strict";
import { ApiError, LimiteDeEnvio, lerRetryAfter } from "../src/api";
import { enviarComEspera, MAX_REENVIOS_429, MSG_ADIADO_ESGOTADO } from "../src/adiado";

/** Relógio e espera falsos: a espera só avança o relógio e anota quanto esperou. */
function relogio() {
  const r = { agora: 1_000_000, esperas: [] as number[], adiados: [] as [number, number][] };
  return {
    r,
    deps: {
      now: () => r.agora,
      sleep: async (ms: number) => { r.esperas.push(ms); r.agora += ms; },
      onAdiado: (ate: number, reenvio: number) => { r.adiados.push([ate, reenvio]); },
    },
  };
}

test("429 com Retry-After: espera o tempo pedido e reenvia a mesma gravação", async () => {
  const { r, deps } = relogio();
  let chamadas = 0;
  const id = await enviarComEspera(async () => {
    chamadas++;
    if (chamadas === 1) throw new LimiteDeEnvio("Você enviou muitos áudios em pouco tempo.", lerRetryAfter("42"));
    return { id: "abc" };
  }, deps);
  assert.deepEqual(id, { id: "abc" });
  assert.equal(chamadas, 2);
  assert.deepEqual(r.esperas, [42_000]);
  assert.deepEqual(r.adiados, [[1_000_000 + 42_000, 1]]); // o popup mostra "tento de novo em 42 s"
});

test("no máximo 3 reenvios: depois disso para e oferece baixar o arquivo", async () => {
  const { r, deps } = relogio();
  let chamadas = 0;
  await assert.rejects(
    enviarComEspera(async () => { chamadas++; throw new LimiteDeEnvio("limite", 10); }, deps),
    (e: unknown) => e instanceof ApiError && !(e instanceof LimiteDeEnvio) && e.message === MSG_ADIADO_ESGOTADO,
  );
  assert.equal(chamadas, 1 + MAX_REENVIOS_429);
  assert.equal(r.esperas.length, MAX_REENVIOS_429);
  assert.deepEqual(r.adiados.map(([, n]) => n), [1, 2, 3]);
});

test("outros erros (API fora, sessão expirada) não esperam nem reenviam", async () => {
  const { r, deps } = relogio();
  let chamadas = 0;
  await assert.rejects(enviarComEspera(async () => { chamadas++; throw new ApiError("Não conseguimos falar com a Ouvira agora."); }, deps));
  assert.equal(chamadas, 1);
  assert.equal(r.esperas.length, 0);
});

test("Retry-After: segundos, data HTTP, ausente ou estranho", () => {
  assert.equal(lerRetryAfter("30"), 30);
  assert.equal(lerRetryAfter("0"), 1);
  assert.equal(lerRetryAfter("99999"), 3600); // nunca mais que a janela de uma hora
  assert.equal(lerRetryAfter(new Date(1_000_000 + 90_000).toUTCString(), 1_000_000), 90);
  assert.equal(lerRetryAfter(null), 60); // CORS sem o cabeçalho exposto: espera um minuto
  assert.equal(lerRetryAfter("  "), 60);
  assert.equal(lerRetryAfter("amanhã"), 60);
});
