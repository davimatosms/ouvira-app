package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.exception.RateLimitedException;
import app.ouvira.api.model.GroqUsage;
import app.ouvira.api.model.Job;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.service.QueueService;
import app.ouvira.api.repository.GroqUsageRepository;
import app.ouvira.api.service.GroqQuotaService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** large-v3 nas gravadas com o turbo de reserva, turbo primeiro ao vivo, uso contado por modelo. */
class TurboReservaTest {

    static final String GRANDE = "whisper-large-v3";
    static final String TURBO = "whisper-large-v3-turbo";

    @TempDir Path dir;
    final List<String> pedidos = new ArrayList<>();
    final List<String> recusam = new ArrayList<>();
    /** Respostas na ordem, por modelo: segundos do retry-after (429) ou 0 (aceita). Sem roteiro, vale {@code recusam}. */
    final Map<String, Deque<Integer>> roteiro = new HashMap<>();
    final Relogio relogio = new Relogio();
    long duracaoDoPedidoSec;
    final GroqQuotaService quota = spy(new GroqQuotaService(mock(GroqUsageRepository.class), null, null, null, relogio,
            1800, 28800, 200000, 5, 3000));

    static final class Relogio extends Clock {
        Instant agora = Instant.parse("2027-01-04T12:00:00Z");

        @Override public Instant instant() { return agora; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }
    GroqSpeechToText stt;
    Path audio;

    @BeforeEach
    void setUp() throws Exception {
        audio = Files.writeString(dir.resolve("a.mp3"), "x");
        List<AudioConverter.Chunk> chunks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            chunks.add(new AudioConverter.Chunk(Files.writeString(dir.resolve("p" + i + ".mp3"), "p" + i), i * 600_000L));
        }
        AudioConverter converter = mock(AudioConverter.class);
        when(converter.splitForTranscription(any(), any())).thenReturn(chunks);
        when(converter.durationSec(any())).thenReturn(1800);
        doReturn(true).when(quota).liveAllowed(anyBoolean(), anyInt());
        ReflectionTestUtils.invokeMethod(quota, "setFallbackModel", TURBO);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer.bindTo(builder).build()
                .expect(ExpectedCount.manyTimes(), requestTo("https://groq.test/v1/audio/transcriptions"))
                .andRespond(pedido -> {
                    String corpo = ((MockClientHttpRequest) pedido).getBodyAsString();
                    String modelo = corpo.contains(TURBO) ? TURBO : GRANDE;
                    pedidos.add(modelo);
                    relogio.agora = relogio.agora.plusSeconds(duracaoDoPedidoSec);
                    Integer passo = roteiro.containsKey(modelo) ? roteiro.get(modelo).poll() : null;
                    int prazo = passo != null ? passo : recusam.contains(modelo) ? (modelo.equals(TURBO) ? 300 : 900) : 0;
                    return prazo > 0
                            ? withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "" + prazo).createResponse(pedido)
                            : withSuccess("{\"duration\":600,\"segments\":[{\"start\":1,\"end\":2,\"text\":\"Oi.\"}]}", MediaType.APPLICATION_JSON).createResponse(pedido);
                });
        stt = new GroqSpeechToText(builder, converter, "chave", GRANDE, "https://groq.test/v1", ms -> {}, quota);
        stt.setFallback(TURBO);
    }

    @Test
    void gravadaUsaOGrandeEContaNele() {
        stt.transcribe(audio, "pt");
        assertEquals(List.of(GRANDE, GRANDE, GRANDE), pedidos);
        verify(quota, times(3)).recordAudio(eq(600), any());
        verify(quota, never()).recordTurboAudio(anyInt(), any());
    }

    @Test
    void semCotaNoGrandeCaiNoTurboSemEsperarENaoInsiste() {
        recusam.add(GRANDE);
        stt.transcribe(audio, "pt");
        assertEquals(List.of(GRANDE, TURBO, TURBO, TURBO), pedidos);
        verify(quota, times(3)).recordTurboAudio(eq(600), any());

        pedidos.clear();
        stt.transcribe(audio, "pt");
        assertEquals(List.of(), pedidos, "o que o turbo já transcreveu fica guardado");
    }

    @Test
    void osDoisRecusandoValeOMenorPrazo() {
        recusam.addAll(List.of(GRANDE, TURBO));
        var e = assertThrows(RateLimitedException.class, () -> stt.transcribe(audio, "pt"));
        assertEquals(300, e.getRetryAfterSec());
        assertEquals(1800, e.getPendingAudioSec());
        assertEquals(List.of(GRANDE, TURBO), pedidos);
    }

    @Test
    void aoVivoUsaOTurboPrimeiroERespeitaAReservaPorModelo() {
        SttScope.live(1, () -> stt.transcribe(audio, "pt"));
        assertEquals(List.of(TURBO, TURBO, TURBO), pedidos);

        pedidos.clear();
        doReturn(false).when(quota).liveAllowed(eq(true), anyInt());
        SttScope.live(2, () -> stt.transcribe(audio, "pt"));
        assertEquals(List.of(GRANDE, GRANDE, GRANDE), pedidos);
    }

    private long prazoAoRecusar(Runnable transcricao) {
        return assertThrows(RateLimitedException.class, transcricao::run).getRetryAfterSec();
    }

    @Test
    void recusasEmPedacosDiferentesValemOPrazoMaisCurto() {
        roteiro.put(GRANDE, new ArrayDeque<>(List.of(120)));
        roteiro.put(TURBO, new ArrayDeque<>(List.of(0, 40000))); // aceita o primeiro, depois bate o limite do dia
        assertEquals(120, prazoAoRecusar(() -> stt.transcribe(audio, "pt")));
        assertEquals(List.of(GRANDE, TURBO, TURBO), pedidos, "o grande, recusado, não é chamado de novo");
        assertEquals(120, quota.sttAllBlockedSec());

        pedidos.clear();
        assertEquals(120, prazoAoRecusar(() -> stt.transcribe(audio, "pt")));
        assertEquals(List.of(), pedidos, "com os dois recusados não gasta pedido");

        relogio.agora = relogio.agora.plusSeconds(121);
        stt.transcribe(audio, "pt");
        assertEquals(List.of(GRANDE, GRANDE), pedidos, "só o que faltava, no modelo que liberou");
    }

    @Test
    void naOrdemInversaTambemValeOPrazoMaisCurto() {
        roteiro.put(TURBO, new ArrayDeque<>(List.of(120))); // ao vivo: turbo primeiro
        roteiro.put(GRANDE, new ArrayDeque<>(List.of(0, 3000)));
        assertEquals(120, prazoAoRecusar(() -> SttScope.live(1, () -> stt.transcribe(audio, "pt"))));
        assertEquals(List.of(TURBO, GRANDE, GRANDE), pedidos);
    }

    @Test
    void prazoVencidoNoMeioDoJobVoltaAoModeloAntesDeReagendar() {
        duracaoDoPedidoSec = 100;
        roteiro.put(GRANDE, new ArrayDeque<>(List.of(120)));
        roteiro.put(TURBO, new ArrayDeque<>(List.of(0, 3000)));
        stt.transcribe(audio, "pt");
        assertEquals(List.of(GRANDE, TURBO, TURBO, GRANDE, GRANDE), pedidos);
    }

    @Test
    void aPrevisaoEsperaOPrimeiroModeloLiberar() {
        quota.sttModelRefused(false, 7200);
        assertEquals(0, quota.sttAllBlockedSec(), "o turbo está livre");
        quota.sttModelRefused(true, 40000);
        assertEquals(7200, quota.sttAllBlockedSec());
        JobQueueRepository jobs = mock(JobQueueRepository.class);
        doReturn(new GroqQuotaService.Remaining(3600, 3600, 3600, 28800,
                OffsetDateTime.parse("2027-01-04T13:00Z"), OffsetDateTime.parse("2027-01-05T00:00Z"))).when(quota).remaining();
        Job job = new Job(1L, "a.webm");
        job.setAudioSeconds(600);
        QueueService fila = new QueueService(jobs, quota, relogio, "America/Sao_Paulo", 1800);
        assertEquals("em cerca de 2 horas", ReflectionTestUtils.invokeMethod(fila, "etaText", job));
    }

    @Test
    void filaEPrevisaoSomamOsDoisModelos() {
        GroqUsageRepository repo = mock(GroqUsageRepository.class);
        when(repo.find(anyString(), anyString(), any())).thenReturn(GroqUsage.EMPTY);
        when(repo.find(eq("STT"), anyString(), any())).thenReturn(new GroqUsage(1800, 5, 0, null, null));
        GroqQuotaService real = new GroqQuotaService(repo, null, null, null,
                Clock.fixed(Instant.parse("2027-01-04T12:00:00Z"), ZoneOffset.UTC), 1800, 28800, 200000, 5, 3000);
        assertEquals(0, real.remaining().hourLeft(), "sem modelo reserva, a hora está cheia");

        ReflectionTestUtils.invokeMethod(real, "setFallbackModel", TURBO);
        assertEquals(1800, real.remaining().hourLeft());
        assertEquals(3600, real.remaining().perHour());
        assertTrue(real.liveAllowed(122));
        assertFalse(real.liveAllowed(false, 122));
    }
}
