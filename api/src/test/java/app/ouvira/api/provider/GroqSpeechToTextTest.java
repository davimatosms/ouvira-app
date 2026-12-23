package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.exception.RateLimitedException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GroqSpeechToTextTest {

    static final String URL = "https://groq.test/v1/audio/transcriptions";

    MockRestServiceServer server;
    List<Long> sleeps = new ArrayList<>();
    GroqSpeechToText stt;
    List<AudioConverter.Chunk> chunks;
    java.time.Instant agora = java.time.Instant.parse("2027-01-04T12:00:00Z");
    final java.time.Clock relogio = new java.time.Clock() {
        @Override public java.time.Instant instant() { return agora; }
        @Override public java.time.ZoneId getZone() { return java.time.ZoneOffset.UTC; }
        @Override public java.time.Clock withZone(java.time.ZoneId zone) { return this; }
    };
    @org.junit.jupiter.api.io.TempDir Path dir;

    @BeforeEach
    void setUp() throws Exception {
        java.nio.file.Files.write(dir.resolve("p0.mp3"), new byte[]{1});
        java.nio.file.Files.write(dir.resolve("p1.mp3"), new byte[]{1});
        chunks = List.of(new AudioConverter.Chunk(dir.resolve("p0.mp3"), 0),
                new AudioConverter.Chunk(dir.resolve("p1.mp3"), 600_000));
        for (var c : chunks) java.nio.file.Files.writeString(c.file(), c.file().getFileName().toString());
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        AudioConverter converter = new AudioConverter() {
            public int durationSec(Path a) { return 700; }
            public Path toWav16kMono(Path a, Path d) { return a; }
            public Path toOpus(Path a, Path d) { return a; }
            public List<Chunk> splitForTranscription(Path a, Path d) { return chunks; }
        };
        stt = new GroqSpeechToText(builder, converter, "chave", "whisper-large-v3", "https://groq.test/v1", sleeps::add, org.mockito.Mockito.spy(new app.ouvira.api.service.GroqQuotaService(org.mockito.Mockito.mock(app.ouvira.api.repository.GroqUsageRepository.class), null, null, null, relogio, 1800, 28800, 200000, 5, 3000)));
    }

    static String json(String... segments) {
        return "{\"text\":\"x\",\"segments\":[" + String.join(",", segments) + "]}";
    }

    static String seg(double s, double e, String t) {
        return "{\"id\":0,\"start\":" + s + ",\"end\":" + e + ",\"text\":\" " + t + "\"}";
    }

    @Test
    void juntaPedacosSomandoOffsetERemovendoSobreposicao() {
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer chave"))
                .andRespond(withSuccess(json(seg(0, 5, "Oi."), seg(598.5, 601.2, "Fim do pedaço um.")),
                        MediaType.APPLICATION_JSON));
        // no pedaço 2, o trecho que começa em 0,3 s (abs. 600,3) já veio do pedaço 1
        server.expect(requestTo(URL)).andRespond(withSuccess(
                json(seg(0.3, 1.5, "Fim do pedaço um."), seg(1.5, 4, "Começo do dois.")), MediaType.APPLICATION_JSON));

        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");

        assertEquals(3, t.segments().size());
        assertEquals(new Transcript.Segment(0, 5000, "Oi."), t.segments().get(0));
        assertEquals(new Transcript.Segment(598_500, 601_200, "Fim do pedaço um."), t.segments().get(1));
        assertEquals(new Transcript.Segment(601_500, 604_000, "Começo do dois."), t.segments().get(2));
        assertEquals("Oi. Fim do pedaço um. Começo do dois.", t.text());
        server.verify();
    }

    @Test
    void textoComAcentosEPontuacaoChegaIntactoAteOsTrechosEOsTurnos() {
        // issue 96: o trecho vinha "Isso cabe no or Cabe mas com uma condi..." (corte no primeiro acento)
        String frase = "Isso cabe no orçamento? Cabe, mas com uma condição. Eu quero um relatório semanal.";
        String fim = "Se em duas semanas o resultado for muito baixo, a gente pausa os anúncios. Combinado.";
        server.expect(requestTo(URL))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(GroqSpeechToText.PROMPT_PT)))
                .andRespond(withSuccess(json(seg(72, 80, frase), seg(80, 88, fim)).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(), MediaType.APPLICATION_JSON));

        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");

        assertEquals(frase, t.segments().get(0).text());
        assertEquals(fim, t.segments().get(1).text());
        List<app.ouvira.api.service.Aligner.Turn> turns = app.ouvira.api.service.Aligner.align(t,
                List.of(new SpeakerSegment(70_000, 90_000, "SPEAKER_00")));
        assertEquals(1, turns.size());
        assertEquals(frase + " " + fim, turns.get(0).text());
        server.verify();
    }

    @Test
    void promptEmPortuguesSoTemEstilo() {
        // O Whisper pode copiar o prompt para a transcrição: nada de vocabulário de assunto aqui.
        assertEquals("Transcrição de uma reunião em português do Brasil, com acentuação e pontuação corretas.",
                GroqSpeechToText.PROMPT_PT);
        String p = GroqSpeechToText.PROMPT_PT.toLowerCase(java.util.Locale.ROOT);
        for (String assunto : List.of("orçamento", "relatório", "decis", "anúncio", "próximos passos", "combinado",
                "obrigad", "pessoal", "projeto", "cliente", "venda", "prazo")) {
            assertFalse(p.contains(assunto), "prompt não pode ter palavra de assunto: " + assunto);
        }
    }

    @Test
    void soMandaOPromptEmPortugues() {
        server.expect(requestTo(URL)).andExpect(content().string(org.hamcrest.Matchers.not(
                org.hamcrest.Matchers.containsString("name=\"prompt\"")))).andRespond(withSuccess(json(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(), MediaType.APPLICATION_JSON));
        stt.transcribe(Path.of("/tmp/a.mp3"), "en");
        server.verify();
    }

    @Test
    void mergeUsaOPontoMedioDaSobreposicao() {
        var parts = List.of(
                List.of(new Transcript.Segment(599_000, 601_000, "a"), new Transcript.Segment(601_100, 602_000, "dup")),
                List.of(new Transcript.Segment(500, 1500, "dup2"), new Transcript.Segment(1200, 3000, "b")));
        var out = GroqSpeechToText.merge(chunks, parts);
        // pedaço 1 fica com start < 601000; pedaço 2 com start abs >= 601000
        assertEquals(List.of("a", "b"), out.stream().map(Transcript.Segment::text).toList());
        assertEquals(601_200, out.get(1).startMs());
    }

    @Test
    void tiraFrasesInventadasNoSilencio() {
        String silencio = "{\"id\":3,\"start\":72.0,\"end\":80.0,\"text\":\" Tchau.\",\"no_speech_prob\":0.95,\"avg_logprob\":-1.4}";
        server.expect(requestTo(URL)).andRespond(withSuccess(
                json(seg(0, 5, "Bom dia, pessoal."), seg(80, 84, "Legenda por Sônia Ruberti"), silencio),
                MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(
                json(seg(1, 3, "Legenda por Sônia Ruberti")), MediaType.APPLICATION_JSON));

        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");

        assertEquals(List.of(new Transcript.Segment(0, 5000, "Bom dia, pessoal.")), t.segments());
        assertEquals("Bom dia, pessoal.", t.text());
        server.verify();
    }

    @Test
    void em429EsperaORetryAfterETentaDeNovo() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "7"));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(0, 1, "a")), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(5, 6, "b")), MediaType.APPLICATION_JSON));

        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");

        assertEquals(List.of(7000L), sleeps);
        assertEquals(2, t.segments().size());
        server.verify();
    }

    @Test
    void depoisDeTresTentativasLancaExcecaoParaAFilaReagendar() {
        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "5"));
        }
        var ex = assertThrows(RateLimitedException.class, () -> stt.transcribe(Path.of("/tmp/a.mp3"), "pt"));
        assertEquals(5, ex.getRetryAfterSec());
        assertEquals(2, sleeps.size());
        server.verify();
    }

    @Test
    void esperaLongaNaoBloqueiaOWorker() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "900"));
        var ex = assertThrows(RateLimitedException.class, () -> stt.transcribe(Path.of("/tmp/a.mp3"), "pt"));
        assertEquals(900, ex.getRetryAfterSec());
        assertTrue(sleeps.isEmpty());
    }

    @Test
    void mensagemDo429DizQualLimiteEstourou() {
        String body = "{\"error\":{\"message\":\"Rate limit reached for model `whisper-large-v3` on seconds of audio per hour (ASH):\\n Limit 7200, Used 6900, Requested 600. Please try again in 1m30s.\",\"type\":\"seconds\",\"code\":\"rate_limit_exceeded\"}}";
        assertEquals("Rate limit reached for model `whisper-large-v3` on seconds of audio per hour (ASH): Limit 7200, Used 6900, "
                + "Requested 600. Please try again in 1m30s.", GroqSpeechToText.limitMessage(body));
        assertEquals("sem mensagem", GroqSpeechToText.limitMessage(""));
        assertEquals("sem mensagem", GroqSpeechToText.limitMessage("<html>"));
    }

    @Test
    void novaTentativaDepoisDo429NaoPagaDeNovoOPedacoQueJaDeuCerto() throws Exception {
        Path audio = java.nio.file.Files.write(dir.resolve("reuniao.webm"), new byte[]{1, 2, 3});
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(0, 1, "a")), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "900"));
        assertThrows(RateLimitedException.class, () -> stt.transcribe(audio, "pt"));
        server.verify();

        agora = agora.plusSeconds(901); // o prazo da Groq venceu
        // a nova tentativa só pede o pedaço 2 à Groq
        server.reset();
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(5, 6, "b")), MediaType.APPLICATION_JSON));
        Transcript t = stt.transcribe(audio, "pt");

        assertEquals("a b", t.text());
        server.verify();
    }

    @Test
    void pedacoGuardadoSemUsoExpira() throws Exception {
        Path audio = java.nio.file.Files.write(dir.resolve("reuniao.webm"), new byte[]{1, 2, 3});
        long[] clock = {1_000_000L};
        stt.now = () -> clock[0];
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(0, 1, "a")), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "900"));
        assertThrows(RateLimitedException.class, () -> stt.transcribe(audio, "pt"));
        assertEquals(1, stt.cachedChunks());

        agora = agora.plusSeconds(901); // o prazo da Groq venceu
        clock[0] += GroqSpeechToText.CACHE_TTL_MS + 1;
        server.reset();
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(0, 1, "a")), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(seg(5, 6, "b")), MediaType.APPLICATION_JSON));
        assertEquals("a b", stt.transcribe(audio, "pt").text());
        server.verify();
    }

    /** Resposta com {@code words} solto ao lado de {@code segments}, palavras sem pontuação. */
    private static String comPalavras(String segments, String... words) {
        StringBuilder w = new StringBuilder();
        for (String x : words) {
            String[] p = x.split("\\|");
            w.append(w.isEmpty() ? "" : ",").append("{\"word\":\"" + p[0] + "\",\"start\":" + p[1] + ",\"end\":" + p[2] + "}");
        }
        return "{\"text\":\"\",\"duration\":10,\"segments\":[" + segments + "],\"words\":[" + w + "]}";
    }

    @Test
    void pedeOTempoPorPalavraNoMesmoPedidoEJuntaComAPontuacaoDoTrecho() {
        server.expect(requestTo(URL))
                .andExpect(content().string(org.hamcrest.Matchers.stringContainsInOrder(
                        "name=\"timestamp_granularities[]\"", "segment", "name=\"timestamp_granularities[]\"", "word")))
                .andRespond(withSuccess(comPalavras(seg(0, 2, "Guarda-chuva? Sim."), "Guarda|0.1|0.4", "chuva|0.4|0.8", "Sim|1.2|1.5"),
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(
                comPalavras(seg(1.5, 3, "Até logo."), "Até|1.5|1.8", "logo|1.9|2.3"), MediaType.APPLICATION_JSON));

        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");

        assertEquals(List.of(new Transcript.Word(100, 800, "Guarda-chuva?"), new Transcript.Word(1_200, 1_500, "Sim.")),
                t.segments().get(0).words());
        assertEquals(List.of(new Transcript.Word(601_500, 601_800, "Até"), new Transcript.Word(601_900, 602_300, "logo.")),
                t.segments().get(1).words(), "o segundo pedaço anda junto com o trecho");
        assertEquals("Guarda-chuva? Sim. Até logo.", t.text());
        server.verify();   // um pedido por pedaço, como antes
    }

    @Test
    void palavrasDeTrechoInventadoSaemComEleENaoDeslocamAsSeguintes() {
        String inventado = "{\"id\":3,\"start\":2.0,\"end\":4.0,\"text\":\" Tchau.\",\"no_speech_prob\":0.95,\"avg_logprob\":-1.4}";
        server.expect(requestTo(URL)).andRespond(withSuccess(comPalavras(seg(0, 2, "Bom dia.") + "," + inventado + "," + seg(4, 6, "Tchau, gente."),
                "Bom|0|0.4", "dia|0.5|0.9", "Tchau|2.1|2.5", "Tchau|4.1|4.5", "gente|4.6|5"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(), MediaType.APPLICATION_JSON));

        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");

        assertEquals("Bom dia. Tchau, gente.", t.text());
        assertEquals(new Transcript.Word(4_100, 4_500, "Tchau,"), t.segments().get(1).words().get(0));
    }

    @Test
    void palavrasQueNaoBatemComOTextoDeixamOTrechoSemTempoPorPalavra() {
        server.expect(requestTo(URL)).andRespond(withSuccess(comPalavras(seg(0, 5, "Um texto bem diferente."),
                "nada|0|1", "a|1|2", "ver|2|3"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(json(), MediaType.APPLICATION_JSON));
        Transcript t = stt.transcribe(Path.of("/tmp/a.mp3"), "pt");
        assertEquals(List.of(new Transcript.Segment(0, 5_000, "Um texto bem diferente.")), t.segments());
    }
}
