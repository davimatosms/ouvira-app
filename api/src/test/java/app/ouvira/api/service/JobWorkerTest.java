package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.exception.LlmRateLimitException;
import app.ouvira.api.exception.PermanentJobException;
import app.ouvira.api.exception.RateLimitedException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

class JobWorkerTest {

    JobQueueRepository jobs = mock(JobQueueRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    MeetingPipeline pipeline = mock(MeetingPipeline.class);
    GroqQuotaService quota = mock(GroqQuotaService.class);
    AdminAlertService alerts = mock(AdminAlertService.class);
    JobWorker worker;

    Job job = spy(new Job(10L, "a.mp3"));
    Meeting meeting = new Meeting(1L, "Daily", "daily", "upload");

    @BeforeEach
    void setUp() {
        worker = new JobWorker(jobs, meetings, pipeline, mock(PlatformTransactionManager.class), quota, alerts, mock(WebhookService.class), java.time.Clock.systemUTC(), true, 30);
        doReturn(5L).when(job).getId();
        when(jobs.save(any(Job.class))).thenAnswer(i -> i.getArgument(0));
        when(jobs.findById(5L)).thenReturn(Optional.of(job));
        when(jobs.lockStuck(any())).thenReturn(List.of());
        when(meetings.findById(10L)).thenReturn(Optional.of(meeting));
    }

    @Test
    void claimMarcaProcessingEContaTentativa() {
        when(jobs.lockNext()).thenReturn(Optional.of(job));

        Optional<Job> claimed = worker.claim();

        assertTrue(claimed.isPresent());
        assertEquals(Job.PROCESSING, job.getStatus());
        assertEquals(1, job.getAttempts());
        assertNotNull(job.getLockedAt());
        assertEquals(Meeting.PROCESSING, meeting.getStatus());
    }

    @Test
    void filaVaziaNaoFazNada() {
        when(jobs.lockNext()).thenReturn(Optional.empty());
        worker.poll();
        verifyNoInteractions(pipeline);
    }

    @Test
    void desligadoNaoConsultaAFila() {
        new JobWorker(jobs, meetings, pipeline, mock(PlatformTransactionManager.class), quota, alerts, mock(WebhookService.class), java.time.Clock.systemUTC(), false, 30).poll();
        verifyNoInteractions(jobs);
    }

    @Test
    void pollProcessaUmJob() {
        when(jobs.lockNext()).thenReturn(Optional.of(job));
        worker.poll();
        verify(pipeline).run(job);
        verify(jobs, times(1)).lockNext();
    }

    @Test
    void falhaVoltaParaAFilaComEsperaCrescente() {
        job.setAttempts(1);
        doThrow(new IllegalStateException("groq 500")).when(pipeline).run(job);

        worker.process(job);

        assertEquals(Job.QUEUED, job.getStatus());
        assertTrue(job.getRunAfter().isAfter(OffsetDateTime.now()));
        assertEquals("groq 500", job.getError());
        assertEquals(Meeting.QUEUED, meeting.getStatus());
        assertNull(meeting.getErrorCode(), "sem errorCode enquanto ainda vai tentar de novo");
    }

    @Test
    void naTerceiraFalhaViraFailed() {
        job.setAttempts(3);
        doThrow(new IllegalStateException("groq 500")).when(pipeline).run(job);

        worker.process(job);

        assertEquals(Job.FAILED, job.getStatus());
        assertEquals(Meeting.FAILED, meeting.getStatus());
        assertEquals(JobWorker.GENERIC_ERROR, meeting.getError());
    }

    @Test
    void falhaPermanenteNaoTentaDeNovo() {
        job.setAttempts(1);
        doThrow(new PermanentJobException(MeetingErrorCode.AUDIO_TOO_LONG, "A reunião passa de 2 horas.")).when(pipeline).run(job);

        worker.process(job);

        assertEquals(Job.FAILED, job.getStatus());
        assertEquals("A reunião passa de 2 horas.", meeting.getError());
        assertEquals(MeetingErrorCode.AUDIO_TOO_LONG, meeting.getErrorCode());
    }

    @Test
    void audioInvalidoFalhaDeVezSemTentarNemAlertarOAdmin() {
        job.setAttempts(1);
        doThrow(new PermanentJobException(MeetingErrorCode.AUDIO_INVALID, "Não foi possível ler este arquivo de áudio."))
                .when(pipeline).run(job);

        worker.process(job);

        assertEquals(Job.FAILED, job.getStatus());
        assertEquals(MeetingErrorCode.AUDIO_INVALID, meeting.getErrorCode());
        verify(pipeline, times(1)).run(job);
        verifyNoInteractions(alerts);
    }

    @Test
    void cotaDoFornecedorReagendaSemGastarTentativa() {
        job.setAttempts(2);
        doThrow(new RateLimitedException("cota", 120)).when(pipeline).run(job);

        worker.process(job);

        assertEquals(Job.QUEUED, job.getStatus());
        assertEquals(1, job.getAttempts());
        assertTrue(job.getRunAfter().isAfter(OffsetDateTime.now().plusSeconds(100)));
    }

    @Test
    void jobTravadoVoltaParaAFila() {
        job.setStatus(Job.PROCESSING);
        job.setAttempts(1);
        job.setLockedAt(OffsetDateTime.now().minusHours(2));
        when(jobs.lockStuck(any())).thenReturn(List.of(job));

        worker.recoverStuck();

        assertEquals(Job.QUEUED, job.getStatus());
        assertNull(job.getLockedAt());
    }

    @Test
    void jobTravadoSemTentativasFalha() {
        job.setStatus(Job.PROCESSING);
        job.setAttempts(3);
        when(jobs.lockStuck(any())).thenReturn(List.of(job));

        worker.recoverStuck();

        assertEquals(Job.FAILED, job.getStatus());
        assertEquals(Meeting.FAILED, meeting.getStatus());
        assertEquals(MeetingErrorCode.INTERNAL, meeting.getErrorCode());
    }

    @Test
    void cotaCheiaAdiaOJobSemGastarTentativa() {
        OffsetDateTime next = OffsetDateTime.parse("2026-11-30T00:00:00Z");
        when(jobs.lockNext()).thenReturn(Optional.of(job));
        when(quota.deferUntil(job)).thenReturn(Optional.of(next));

        worker.poll();

        assertEquals(Job.QUEUED, job.getStatus());
        assertEquals(0, job.getAttempts());
        assertEquals(next, job.getRunAfter());
        verifyNoInteractions(pipeline);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "TRANSCRIBE, TRANSCRIPTION_FAILED",
            "DIARIZE, DIARIZATION_FAILED",
            "SUMMARIZE, SUMMARY_FAILED",
            "PREPARE, INTERNAL",
            "ALIGN, INTERNAL",
            "SAVE, INTERNAL"})
    void falhaDefinitivaGravaErrorCodeDaEtapa(String step, MeetingErrorCode esperado) {
        job.setAttempts(3);
        doAnswer(i -> {
            job.setStep(step);
            throw new IllegalStateException("falhou em " + step);
        }).when(pipeline).run(job);

        worker.process(job);

        assertEquals(Meeting.FAILED, meeting.getStatus());
        assertEquals(esperado, meeting.getErrorCode());
    }

    @Test
    void limiteDaGroqNoResumoViraQuotaExceeded() {
        job.setAttempts(3);
        doAnswer(i -> {
            job.setStep("SUMMARIZE");
            throw new LlmRateLimitException("O limite gratuito da Groq foi atingido.");
        }).when(pipeline).run(job);

        worker.process(job);

        assertEquals(MeetingErrorCode.QUOTA_EXCEEDED, meeting.getErrorCode());
    }

    @Test
    void claimLimpaErrorCodeAnterior() {
        meeting.setStatus(Meeting.FAILED);
        meeting.setErrorCode(MeetingErrorCode.SUMMARY_FAILED);
        when(jobs.lockNext()).thenReturn(Optional.of(job));

        worker.claim();

        assertNull(meeting.getErrorCode());
    }

    @Test
    void falhaDefinitivaAlertaOAdminPorCodigo() {
        job.setAttempts(3);
        doThrow(new IllegalStateException("groq 500")).when(pipeline).run(job);

        worker.process(job);

        verify(alerts).alert(eq("job-failed:INTERNAL"), contains("INTERNAL"), contains("groq 500"));
    }

    @Test
    void falhaComNovaTentativaNaoAlerta() {
        job.setAttempts(1);
        doThrow(new IllegalStateException("groq 500")).when(pipeline).run(job);

        worker.process(job);

        verifyNoInteractions(alerts);
    }

    @Test
    void jobTravadoQueFalhaDeVezAlerta() {
        job.setStatus(Job.PROCESSING);
        job.setAttempts(3);
        when(jobs.lockStuck(any())).thenReturn(List.of(job));

        worker.recoverStuck();

        verify(alerts).alert(eq("job-failed:INTERNAL"), any(), any());
    }

    @Test
    void logsDoJobLevamIdNoMdcELimpamNoFim() {
        String[] seen = new String[3];
        doAnswer(i -> {
            seen[0] = org.slf4j.MDC.get("requestId");
            seen[1] = org.slf4j.MDC.get("jobId");
            seen[2] = org.slf4j.MDC.get("meetingId");
            return null;
        }).when(pipeline).run(job);

        worker.process(job);

        assertArrayEquals(new String[] {"job-5", "5", "10"}, seen);
        assertNull(org.slf4j.MDC.get("jobId"));
        assertNull(org.slf4j.MDC.get("requestId"));
    }
}
