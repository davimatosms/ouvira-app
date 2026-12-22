package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.model.GroqUsage;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.GroqUsageRepository;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.service.AdminAlertService;
import app.ouvira.api.service.GroqQuotaService;
import app.ouvira.api.service.JobWorker;
import app.ouvira.api.service.MeetingPipeline;
import app.ouvira.api.service.QueueService;
import app.ouvira.api.service.WebhookService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.RestClient;

/**
 * Espera pela cota da Groq com relógio falso, na linha do tempo medida em produção em 22/12/2026 (job 20):
 * reunião de 2361 s em 4 pedaços, 3 transcritos, 429 às 18:04:54 com "tentar em 1118 s". Worker, cota e
 * provider são os de verdade; só o banco, a Groq (HTTP) e o resto do pipeline são falsos.
 */
class EsperaCotaGroqTest {

    static final class Relogio extends Clock {
        Instant agora = Instant.parse("2026-12-22T18:04:26Z");

        void em(String hora) {
            agora = Instant.parse("2026-12-22T" + hora + "Z");
        }

        @Override public Instant instant() { return agora; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    static final String URL = "https://groq.test/v1/audio/transcriptions";

    @TempDir Path dir;
    final Relogio relogio = new Relogio();
    final Map<String, GroqUsage> uso = new HashMap<>();
    final GroqUsageRepository usoRepo = mock(GroqUsageRepository.class);
    final JobQueueRepository jobs = mock(JobQueueRepository.class);
    final MeetingPipeline pipeline = mock(MeetingPipeline.class);
    final Meeting meeting = new Meeting(7L, "Reunião", "geral", "pt");

    MockRestServiceServer groq;
    GroqSpeechToText stt;
    GroqQuotaService quota;
    JobWorker worker;
    QueueService fila;
    Job job;
    Path audio;

    @BeforeEach
    void setUp() throws Exception {
        audio = Files.writeString(dir.resolve("reuniao.webm"), "x");
        List<AudioConverter.Chunk> chunks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            chunks.add(new AudioConverter.Chunk(dir.resolve("p" + i + ".mp3"), i * 600_000L));
            Files.writeString(chunks.get(i).file(), "x");
        }
        AudioConverter converter = new AudioConverter() {
            public int durationSec(Path a) { return a.equals(audio) ? 2361 : a.endsWith("p3.mp3") ? 561 : 600; }
            public Path toWav16kMono(Path a, Path d) { return a; }
            public Path toOpus(Path a, Path d) { return a; }
            public List<Chunk> splitForTranscription(Path a, Path d) { return chunks; }
        };

        doAnswer(i -> {
            uso.merge(i.getArgument(0) + "|" + i.getArgument(1) + "|" + i.getArgument(2),
                    new GroqUsage(i.getArgument(3), i.getArgument(4), i.<Long>getArgument(5), null, null),
                    (a, b) -> new GroqUsage(a.audioSeconds() + b.audioSeconds(), a.requests() + b.requests(),
                            a.tokens() + b.tokens(), null, null));
            return null;
        }).when(usoRepo).add(anyString(), anyString(), any(), anyInt(), anyInt(), anyLong(), any(), any());
        when(usoRepo.find(anyString(), anyString(), any())).thenAnswer(i -> uso.getOrDefault(
                i.getArgument(0) + "|" + i.getArgument(1) + "|" + i.getArgument(2), GroqUsage.EMPTY));
        quota = new GroqQuotaService(usoRepo, null, null, converter, relogio, 1800, 28800, 200000, 5, 3000);

        RestClient.Builder builder = RestClient.builder();
        groq = MockRestServiceServer.bindTo(builder).build();
        stt = new GroqSpeechToText(builder, converter, "chave", "whisper-large-v3", "https://groq.test/v1",
                ms -> relogio.agora = relogio.agora.plusMillis(ms), quota);

        job = new Job(1L, "a.webm");
        ReflectionTestUtils.setField(job, "id", 20L);
        job.setAudioSeconds(2361);
        job.setRunAfter(OffsetDateTime.now(relogio));
        when(jobs.lockNext()).thenAnswer(i -> Optional.of(job).filter(j -> Job.QUEUED.equals(j.getStatus())
                && (j.getRunAfter() == null || !j.getRunAfter().isAfter(OffsetDateTime.now(relogio)))));
        when(jobs.findById(20L)).thenReturn(Optional.of(job));
        when(jobs.save(any())).thenAnswer(i -> i.getArgument(0));
        MeetingRepository meetings = mock(MeetingRepository.class);
        when(meetings.findById(1L)).thenReturn(Optional.of(meeting));
        doAnswer(i -> {
            stt.transcribe(audio, "pt");
            job.setStatus(Job.DONE);
            return null;
        }).when(pipeline).run(job);
        worker = new JobWorker(jobs, meetings, pipeline, mock(PlatformTransactionManager.class), quota,
                mock(AdminAlertService.class), mock(WebhookService.class), relogio, true, 30);
        fila = new QueueService(jobs, quota, relogio, "America/Sao_Paulo", 1800);
    }

    private void groqAceita(int pedacos) {
        for (int i = 0; i < pedacos; i++) {
            groq.expect(requestTo(URL)).andRespond(withSuccess(
                    "{\"duration\":600,\"segments\":[{\"start\":1,\"end\":2,\"text\":\"Oi.\"}]}", MediaType.APPLICATION_JSON));
        }
    }

    private void groqRecusa(int retryAfter) {
        groq.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .header("retry-after", String.valueOf(retryAfter)));
    }

    /** 18:04: três pedaços passam e o quarto é recusado duas vezes. */
    private void primeiraPassada() {
        groqAceita(3);
        groqRecusa(11);
        groqRecusa(1118);
        worker.poll();
        groq.verify();
        groq.reset();
        assertEquals(Job.QUEUED, job.getStatus());
    }

    @Test
    void retomaNoPrazoDaGroqEnviandoSoOPedacoQueFalta() {
        primeiraPassada();
        Instant prazo = job.getRunAfter().toInstant();
        assertEquals("em alguns minutos", fila.info(meeting, job).etaText(), "faltam 18 min, não os 55 até as 19h");

        groqAceita(1);
        relogio.agora = prazo.plusSeconds(1); // 18:23:33
        worker.poll();

        groq.verify();
        assertEquals(Job.DONE, job.getStatus(), "adiado até " + job.getRunAfter());
    }

    @Test
    void novaRecusaDaGroqDaOutroPrazoSemGastarTentativa() {
        primeiraPassada();
        for (int i = 0; i < 4; i++) { // mais que as 3 tentativas do job
            relogio.agora = job.getRunAfter().toInstant().plusSeconds(1);
            groqRecusa(300);
            worker.poll();
            groq.verify();
            groq.reset();
            assertEquals(Job.QUEUED, job.getStatus());
            assertEquals(0, job.getAttempts());
            assertEquals(relogio.agora.plusSeconds(300), job.getRunAfter().toInstant());
            worker.poll(); // antes do prazo: nada vai para a Groq
            groq.verify();
        }
        relogio.agora = job.getRunAfter().toInstant().plusSeconds(1);
        groqAceita(1);
        worker.poll();
        groq.verify();
        assertEquals(Job.DONE, job.getStatus());
    }

    @Test
    void comReuniaoAoVivoAReservaDaHoraContinuaValendo() {
        primeiraPassada();
        when(usoRepo.countLiveMeetings()).thenReturn(1L);
        relogio.agora = job.getRunAfter().toInstant().plusSeconds(1);
        worker.poll();
        assertEquals(Instant.parse("2026-12-22T19:00:00Z"), job.getRunAfter().toInstant());
        groq.verify();
    }

    @Test
    void limiteDoDiaContaSoOQueFalta() {
        primeiraPassada();
        String dia = "STT|DAY|" + OffsetDateTime.parse("2026-12-22T00:00Z");
        uso.put(dia, new GroqUsage(28800 - 600, 9, 0, null, null)); // cabem os 561 s que faltam, não os 2361 s
        relogio.agora = job.getRunAfter().toInstant().plusSeconds(1);
        groqAceita(1);
        worker.poll();
        groq.verify();
        assertEquals(Job.DONE, job.getStatus());
    }
}
