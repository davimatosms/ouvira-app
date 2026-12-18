package app.ouvira.api.provider;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.exception.RateLimitedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class DeepgramSpeechToTextTest {

    static final String URL = "https://deepgram.test/v1/listen";

    /** Duas falas do falante 0 seguidas e uma do falante 1, como a Deepgram devolve com utterances=true. */
    static final String RESPOSTA = """
            {"metadata":{"duration":12.0},
             "results":{
               "channels":[{"alternatives":[{"transcript":"Bom dia. Vamos começar? Pode ser.","words":[]}]}],
               "utterances":[
                 {"start":0.5,"end":2.0,"speaker":0,"transcript":"Bom dia."},
                 {"start":2.2,"end":5.0,"speaker":0,"transcript":"Vamos começar?"},
                 {"start":6.0,"end":8.5,"speaker":1,"transcript":"Pode ser."}]}}
            """;

    @TempDir Path dir;
    MockRestServiceServer server;
    Path webm;
    Path wav;
    int durationSec = 12;
    SpeechToText reservaStt;
    Diarizer reservaDiarizer;
    DeepgramSpeechToText dg;

    @BeforeEach
    void setUp() throws Exception {
        webm = Files.write(dir.resolve("reuniao.webm"), new byte[]{1, 2, 3});
        wav = Files.write(dir.resolve("reuniao.wav"), new byte[]{1, 2, 3});
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        AudioConverter converter = new AudioConverter() {
            public int durationSec(Path a) { return durationSec; }
            public Path toWav16kMono(Path a, Path d) { return a; }
            public Path toOpus(Path a, Path d) { return a; }
            public List<Chunk> splitForTranscription(Path a, Path d) { return List.of(new Chunk(a, 0)); }
        };
        dg = new DeepgramSpeechToText(builder, converter, "chave-dg", "nova-3", "pt-BR", "https://deepgram.test/v1",
                provider(() -> reservaStt), provider(() -> reservaDiarizer));
    }

    @SuppressWarnings("unchecked")
    static <T> ObjectProvider<T> provider(java.util.function.Supplier<T> bean) {
        ObjectProvider<T> p = mock(ObjectProvider.class);
        when(p.orderedStream()).thenAnswer(i -> bean.get() == null ? Stream.empty() : Stream.of(bean.get()));
        return p;
    }

    @Test
    void transcreveComNova3EmPortuguesSemTreinoEDevolveUmaFrasePorFala() {
        server.expect(requestTo(startsWith(URL))).andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Token chave-dg"))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, "audio/webm"))
                .andExpect(queryParam("model", "nova-3"))
                .andExpect(queryParam("language", "pt-BR"))
                .andExpect(queryParam("diarize", "true"))
                .andExpect(queryParam("utterances", "true"))
                .andExpect(queryParam("mip_opt_out", "true"))
                .andRespond(withSuccess(RESPOSTA, MediaType.APPLICATION_JSON));

        Transcript t = dg.transcribe(webm, "pt");

        assertEquals(List.of(new Transcript.Segment(500, 2000, "Bom dia."),
                new Transcript.Segment(2200, 5000, "Vamos começar?"),
                new Transcript.Segment(6000, 8500, "Pode ser.")), t.segments());
        assertEquals("Bom dia. Vamos começar? Pode ser.", t.text());
        server.verify();
    }

    @Test
    void falantesDaTranscricaoSaoReaproveitadosSemPagarOAudioDeNovo() {
        server.expect(requestTo(startsWith(URL))).andRespond(withSuccess(RESPOSTA, MediaType.APPLICATION_JSON));

        dg.transcribe(webm, "pt");
        List<SpeakerSegment> falantes = dg.diarize(wav);

        assertEquals(List.of(new SpeakerSegment(500, 5000, "SPEAKER_00"), new SpeakerSegment(6000, 8500, "SPEAKER_01")),
                falantes);
        server.verify(); // um pedido só
    }

    @Test
    void semTranscricaoAntesOuComOutraDuracaoPedeOsFalantesParaADeepgram() {
        server.expect(requestTo(startsWith(URL))).andRespond(withSuccess(RESPOSTA, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith(URL))).andExpect(header(HttpHeaders.CONTENT_TYPE, "audio/wav"))
                .andExpect(queryParam("mip_opt_out", "true"))
                .andRespond(withSuccess(RESPOSTA, MediaType.APPLICATION_JSON));

        dg.transcribe(webm, "pt");
        durationSec = 300; // outro áudio: não vale reaproveitar
        List<SpeakerSegment> falantes = dg.diarize(wav);

        assertEquals(2, falantes.size());
        server.verify();
    }

    @Test
    void falhaNaDeepgramCaiNaTranscricaoDeReserva() {
        Transcript daGroq = new Transcript("pt", "da reserva", List.of(new Transcript.Segment(0, 1000, "da reserva")));
        reservaStt = (audio, lang) -> daGroq;
        server.expect(requestTo(startsWith(URL))).andRespond(withServerError());

        assertSame(daGroq, dg.transcribe(webm, "pt"));
    }

    @Test
    void semReservaUm429VoltaParaAFilaComOTempoPedido() {
        HttpHeaders headers = new HttpHeaders();
        headers.add("Retry-After", "30");
        server.expect(requestTo(startsWith(URL)))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).headers(headers));

        RateLimitedException e = assertThrows(RateLimitedException.class, () -> dg.transcribe(webm, "pt"));
        assertEquals(30, e.getRetryAfterSec());
    }

    @Test
    void falhaNosFalantesUsaODiarizadorDeReservaOuSegueSemSeparacao() {
        List<SpeakerSegment> doSherpa = List.of(new SpeakerSegment(0, 1000, "SPEAKER_03"));
        server.expect(requestTo(startsWith(URL))).andRespond(withServerError());
        server.expect(requestTo(startsWith(URL))).andRespond(withServerError());

        reservaDiarizer = audio -> doSherpa;
        assertEquals(doSherpa, dg.diarize(wav));
        reservaDiarizer = null;
        assertEquals(List.of(), dg.diarize(wav));
        server.verify();
    }

    @Test
    void reservaNuncaEhElaMesma() {
        reservaStt = dg;
        server.expect(requestTo(startsWith(URL))).andRespond(withServerError());

        assertThrows(IllegalStateException.class, () -> dg.transcribe(webm, "pt"));
    }

    @Test
    void tipoDoArquivoVaiNoContentType() {
        assertEquals("audio/ogg", DeepgramSpeechToText.mediaType(Path.of("a.opus")).toString());
        assertEquals("audio/mpeg", DeepgramSpeechToText.mediaType(Path.of("a.MP3")).toString());
        assertEquals("application/octet-stream", DeepgramSpeechToText.mediaType(Path.of("semextensao")).toString());
    }

    // ---- desligada por padrão ----

    final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withBean(AudioConverter.class, () -> mock(AudioConverter.class))
            .withUserConfiguration(DeepgramSpeechToText.class);

    @Test
    void semConfiguracaoNaoExiste() {
        contexto.run(ctx -> assertFalse(ctx.containsBean("deepgramSpeechToText")));
    }

    @Test
    void comChaveMasSemLigarNaoExiste() {
        contexto.withPropertyValues("ouvira.deepgram.api-key=x")
                .run(ctx -> assertTrue(ctx.getBeansOfType(DeepgramSpeechToText.class).isEmpty()));
    }

    @Test
    void ligadaSemChaveNaoExiste() {
        contexto.withPropertyValues("ouvira.deepgram.enabled=true")
                .run(ctx -> assertTrue(ctx.getBeansOfType(DeepgramSpeechToText.class).isEmpty()));
    }

    @Test
    void ligadaComChaveExiste() {
        contexto.withPropertyValues("ouvira.deepgram.enabled=true", "ouvira.deepgram.api-key=x")
                .run(ctx -> assertEquals(1, ctx.getBeansOfType(DeepgramSpeechToText.class).size()));
    }

    @Test
    void ligadaPassaNaFrenteDaGroqEDoSherpaQueFicamDeReserva() {
        SpeechToText groq = (a, l) -> null;
        Diarizer sherpa = a -> List.of();
        new ApplicationContextRunner()
                .withBean(AudioConverter.class, () -> mock(AudioConverter.class))
                .withBean("groqSpeechToText", SpeechToText.class, () -> groq)
                .withBean("sherpaDiarizer", Diarizer.class, () -> sherpa)
                .withUserConfiguration(DeepgramSpeechToText.class, FakeProvidersConfig.class)
                .withPropertyValues("ouvira.deepgram.enabled=true", "ouvira.deepgram.api-key=x")
                .run(ctx -> {
                    assertInstanceOf(DeepgramSpeechToText.class, ctx.getBean(SpeechToText.class));
                    assertInstanceOf(DeepgramSpeechToText.class, ctx.getBean(Diarizer.class));
                    assertEquals(2, ctx.getBeansOfType(SpeechToText.class).size()); // sem o falso
                });
    }
}
