package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.model.Task;
import org.mockito.ArgumentCaptor;
import app.ouvira.api.exception.PermanentJobException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.provider.Diarizer;
import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.provider.SpeechToText;
import app.ouvira.api.provider.Transcript;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.LocalDate;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.PlatformTransactionManager;

class MeetingPipelineTest {

    SpeechToText stt = mock(SpeechToText.class);
    Diarizer diarizer = mock(Diarizer.class);
    SummaryService summaryService = mock(SummaryService.class);
    AudioStorage storage = mock(AudioStorage.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    JobQueueRepository jobs = mock(JobQueueRepository.class);
    UsageService usage = mock(UsageService.class);
    MeetingNotifier notifier = mock(MeetingNotifier.class);
    ChunkIndexer indexer = mock(ChunkIndexer.class);
    app.ouvira.api.provider.AudioConverter converter = mock(app.ouvira.api.provider.AudioConverter.class);
    PlanService plans = mock(PlanService.class);
    MeetingPipeline pipeline;

    Job job = spy(new Job(10L, "a.mp3"));
    Meeting meeting = spy(new Meeting(1L, "Daily", "daily", "upload"));

    @BeforeEach
    void setUp() {
        when(plans.audioRetentionDays(anyLong())).thenReturn(365);
        pipeline = new MeetingPipeline(stt, diarizer, summaryService, storage, converter, meetings, speakers, segments, summaries, tasks,
                jobs, usage, notifier, mock(WebhookService.class), indexer, mock(PlatformTransactionManager.class), plans, null, null, null);
        doReturn(5L).when(job).getId();
        doReturn(10L).when(meeting).getId();
        when(converter.durationSec(any())).thenReturn(62);
        when(converter.toWav16kMono(any(), any())).thenReturn(Path.of("/tmp/a-16k.wav"));
        when(storage.exists("a.mp3")).thenReturn(true);
        when(storage.resolve("a.mp3")).thenReturn(Path.of("/tmp/a.mp3"));
        org.springframework.test.util.ReflectionTestUtils.setField(meeting, "createdAt",
                java.time.OffsetDateTime.parse("2026-11-20T15:00:00Z"));
        when(meetings.findById(10L)).thenReturn(Optional.of(meeting));
        when(jobs.findById(5L)).thenReturn(Optional.of(job));
        when(speakers.save(any(Speaker.class))).thenAnswer(i -> i.getArgument(0));
        when(stt.transcribe(any(), eq("pt"))).thenReturn(new Transcript("pt", "Oi, tudo bem? Tchau, até amanhã.", List.of(
                new Transcript.Segment(0, 5000, "Oi, tudo bem?"), new Transcript.Segment(5000, 61_500, "Tchau, até amanhã."))));
        when(diarizer.diarize(any())).thenReturn(List.of(
                new SpeakerSegment(0, 5000, "SPEAKER_00"), new SpeakerSegment(5000, 61_500, "SPEAKER_01")));
        when(summaryService.modelName()).thenReturn("modelo-x");
        when(summaryService.summarize(anyList(), eq("daily"), any())).thenReturn(new MeetingSummary("Resumo",
                List.of("Decisão"), List.of(new MeetingSummary.Task("Fazer X", "Ana", "2026-12-01", 5))));
    }

    @Test
    void corrigePrazoComAnoErrado() {
        LocalDate reuniao = LocalDate.of(2026, 12, 13);
        assertEquals(LocalDate.of(2027, 1, 10), MeetingPipeline.fixDue(LocalDate.of(2026, 1, 10), reuniao));
        assertEquals(LocalDate.of(2026, 12, 20), MeetingPipeline.fixDue(LocalDate.of(2026, 12, 20), reuniao));
        assertEquals(reuniao, MeetingPipeline.fixDue(reuniao, reuniao));
        assertNull(MeetingPipeline.fixDue(LocalDate.of(2026, 12, 1), reuniao)); // passado recente
        assertNull(MeetingPipeline.fixDue(LocalDate.of(2024, 1, 10), reuniao)); // muito antigo
        assertNull(MeetingPipeline.fixDue(null, reuniao));
    }

    @Test
    void dataDaReuniaoUsaFusoDeSaoPaulo() {
        Meeting m = new Meeting(1L, "x", "geral", "upload");
        org.springframework.test.util.ReflectionTestUtils.setField(m, "createdAt",
                java.time.OffsetDateTime.parse("2026-12-14T01:30:00Z"));
        assertEquals(LocalDate.of(2026, 12, 13), MeetingPipeline.meetingDate(m));
    }

    @Test
    void semFalaFalhaComNoSpeechSemResumoNemEmail() {
        when(stt.transcribe(any(), eq("pt"))).thenReturn(new Transcript("pt", "Obrigado.", List.of(
                new Transcript.Segment(0, 5000, "Obrigado."), new Transcript.Segment(5000, 9000, " ... "))));
        app.ouvira.api.exception.PermanentJobException e =
                org.junit.jupiter.api.Assertions.assertThrows(app.ouvira.api.exception.PermanentJobException.class, () -> pipeline.run(job));
        assertEquals(app.ouvira.api.model.MeetingErrorCode.NO_SPEECH, e.getCode());
        verify(summaryService, never()).summarize(anyList(), anyString(), any());
        verify(usage, never()).addSeconds(anyLong(), org.mockito.ArgumentMatchers.anyInt());
        verify(notifier, never()).meetingReady(anyLong(), anyLong(), any(), any());
    }

    @Test
    void contaSoPalavrasDeVerdade() {
        assertEquals(0, MeetingPipeline.words(new Transcript("pt", "", List.of())));
        assertEquals(4, MeetingPipeline.words(new Transcript("pt", "x", List.of(
                new Transcript.Segment(0, 1, "  Bom dia, pessoal - 2026 "), new Transcript.Segment(1, 2, "...")))));
    }

    @Test
    void rodaTodasAsEtapasEFinalizaGuardandoOAudio() {
        pipeline.run(job);

        InOrder order = inOrder(meetings, usage, storage);
        order.verify(meetings).updateProgress(10L, "PREPARE", 5);
        order.verify(meetings).updateProgress(10L, "TRANSCRIBE", 15);
        order.verify(meetings).updateProgress(10L, "DIARIZE", 45);
        order.verify(meetings).updateProgress(10L, "ALIGN", 60);
        order.verify(meetings).updateProgress(10L, "SUMMARIZE", 70);
        order.verify(meetings).updateProgress(10L, "SAVE", 90);
        order.verify(usage).addSeconds(1L, 62);
        verify(storage, never()).delete(anyString());
        // sem versão leve (conversor devolveu nada), o original é que fica guardado
        assertEquals("a.mp3", meeting.getAudioPath());
        assertEquals("audio/mpeg", meeting.getAudioContentType());
        assertNotNull(meeting.getAudioExpiresAt());
        assertEquals(Meeting.DONE, meeting.getStatus());
        assertEquals(100, meeting.getProgress());
        assertEquals(62, meeting.getDurationS());
        assertEquals(Job.DONE, job.getStatus());
        assertNull(job.getAudioPath());
        verify(speakers, times(2)).save(any(Speaker.class));
        verify(segments).saveAll(anyList());
        ArgumentCaptor<Task> task = ArgumentCaptor.forClass(Task.class);
        verify(tasks).save(task.capture());
        assertEquals("Fazer X", task.getValue().getDescription());
        assertEquals("Ana", task.getValue().getAssignee());
        assertEquals(5000, task.getValue().getStartMs());
        assertEquals(java.time.LocalDate.of(2026, 12, 1), task.getValue().getDueDate());
        ArgumentCaptor<app.ouvira.api.model.Summary> summary = ArgumentCaptor.forClass(app.ouvira.api.model.Summary.class);
        verify(summaries).save(summary.capture());
        assertEquals("Resumo", summary.getValue().getSummaryMd());
        assertEquals(List.of("Decisão"), summary.getValue().getDecisions());
        assertEquals("modelo-x", summary.getValue().getModel());
    }

    @Test
    void guardaAVersaoOpusEApagaOOriginal(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        Path opus = dir.resolve("audio.ogg");
        java.nio.file.Files.write(opus, new byte[] {1, 2, 3, 4});
        when(converter.toOpus(any(), any())).thenReturn(opus);
        when(storage.save(any(), eq("ogg"))).thenReturn("novo.ogg");

        pipeline.run(job);

        assertEquals("novo.ogg", meeting.getAudioPath());
        assertEquals(4L, meeting.getAudioSizeBytes());
        assertEquals("audio/ogg", meeting.getAudioContentType());
        assertTrue(meeting.getAudioExpiresAt().isAfter(java.time.OffsetDateTime.now().plusDays(364)));
        verify(storage).delete("a.mp3");
        assertNull(job.getAudioPath());
    }

    @Test
    void falhaNaConversaoParaOpusMantemOOriginalGuardado() {
        when(converter.toOpus(any(), any())).thenThrow(new IllegalStateException("ffmpeg sem libopus"));
        pipeline.run(job);
        assertEquals("a.mp3", meeting.getAudioPath());
        assertEquals(Meeting.DONE, meeting.getStatus());
        verify(storage, never()).delete(anyString());
    }

    @Test
    void indexaParaOPerguntarEFalhaDoIndiceNaoDerrubaAReuniao() {
        doThrow(new IllegalStateException("onnx quebrou")).when(indexer).index(10L);
        pipeline.run(job);
        verify(indexer).index(10L);
        verify(notifier).meetingReady(anyLong(), eq(10L), any(), any());
    }

    @Test
    void diarizacaoRecebeOWavConvertidoEATranscricaoOAudioOriginal() {
        pipeline.run(job);
        verify(diarizer).diarize(Path.of("/tmp/a-16k.wav"));
        verify(stt).transcribe(Path.of("/tmp/a.mp3"), "pt");
    }

    @Test
    void audioAusenteFalhaSemNovaTentativa() {
        when(storage.exists("a.mp3")).thenReturn(false);
        assertThrows(PermanentJobException.class, () -> pipeline.run(job));
        verify(stt, never()).transcribe(any(), anyString());
    }

    @Test
    void reuniaoComMaisDeDuasHorasFalhaSemNovaTentativa() {
        when(converter.durationSec(any())).thenReturn(2 * 3600 + 1);
        assertThrows(PermanentJobException.class, () -> pipeline.run(job));
        verify(stt, never()).transcribe(any(), anyString());
        verify(storage, never()).delete(anyString());
        verify(usage, never()).addSeconds(anyLong(), anyInt());
    }

    @Test
    void falhaDoProvedorNaoApagaOAudio() {
        when(diarizer.diarize(any())).thenThrow(new IllegalStateException("sherpa fora do ar"));
        assertThrows(IllegalStateException.class, () -> pipeline.run(job));
        verify(storage, never()).delete(anyString());
        assertNotEquals(Meeting.DONE, meeting.getStatus());
    }

    @Test
    void resumoQueFalhaSalvaATranscricaoComAvisoSemVoltarParaAFila() {
        when(summaryService.summarize(anyList(), eq("daily"), any()))
                .thenThrow(new app.ouvira.api.exception.LlmException("A Groq respondeu com erro HTTP 400."));

        pipeline.run(job);

        assertEquals(Meeting.DONE, meeting.getStatus());
        assertEquals(Job.DONE, job.getStatus());
        verify(segments).saveAll(anyList());
        verify(tasks, never()).save(any(Task.class));
        ArgumentCaptor<app.ouvira.api.model.Summary> summary = ArgumentCaptor.forClass(app.ouvira.api.model.Summary.class);
        verify(summaries).save(summary.capture());
        assertEquals(MeetingPipeline.SUMMARY_FAILED, summary.getValue().getSummaryMd());
        assertEquals(List.of(), summary.getValue().getDecisions());
    }
}
