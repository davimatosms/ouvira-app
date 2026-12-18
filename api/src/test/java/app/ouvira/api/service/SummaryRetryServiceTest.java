package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.TooManyRequestsException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Summary;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

class SummaryRetryServiceTest {

    MeetingRepository meetings = mock(MeetingRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    SummaryService summaryService = mock(SummaryService.class);
    MeetingPipeline pipeline = mock(MeetingPipeline.class);
    GroqQuotaService quota = mock(GroqQuotaService.class);
    ExecutorService executor = mock(ExecutorService.class);
    SummaryRetryService service;

    Meeting meeting = new Meeting(1L, "PLG", "geral", "bot");
    Summary failedSummary = new Summary(15L, "O resumo desta reunião não ficou pronto: a IA falhou ao resumir. "
            + "A transcrição está completa abaixo. Para tentar o resumo de novo, use Reprocessar.", List.of(), "m");

    @BeforeEach
    void setUp() {
        service = new SummaryRetryService(meetings, segments, speakers, summaries, summaryService, pipeline, quota,
                mock(PlatformTransactionManager.class), executor);
        meeting.setStatus(Meeting.DONE);
        ReflectionTestUtils.setField(meeting, "createdAt", OffsetDateTime.parse("2026-12-17T19:00:00Z"));
        when(meetings.findByIdAndOwnerId(15L, 1L)).thenReturn(Optional.of(meeting));
        when(summaries.findById(15L)).thenReturn(Optional.of(failedSummary));
        Speaker davi = new Speaker(15L, "S1");
        ReflectionTestUtils.setField(davi, "id", 7L);
        when(speakers.findByMeetingIdOrderByIdAsc(15L)).thenReturn(List.of(davi));
        when(segments.findByMeetingIdOrderByStartMsAsc(15L)).thenReturn(List.of(
                new Segment(15L, 7L, 0, 4000, "Bom dia."), new Segment(15L, 7L, 4000, 5000, "  "),
                new Segment(15L, 7L, 5000, 9000, "Vamos falar do PLG.")));
        when(quota.llmDeferUntil(anyLong(), anyDouble())).thenReturn(Optional.empty());
        doAnswer(i -> { ((Runnable) i.getArgument(0)).run(); return null; }).when(executor).execute(any());
    }

    @Test
    void refazSoOResumoAPartirDaTranscricaoSalva() {
        MeetingSummary novo = new MeetingSummary("Resumo novo", List.of("Decisão"), List.of());
        when(summaryService.summarize(anyList(), eq("geral"), any())).thenReturn(novo);

        assertTrue(service.start(1L, 15L).running());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Aligner.Turn>> turns = ArgumentCaptor.forClass(List.class);
        verify(summaryService).summarize(turns.capture(), eq("geral"), eq(java.time.LocalDate.of(2026, 12, 17)));
        assertEquals(List.of(new Aligner.Turn("S1", 0, 4000, "Bom dia."),
                new Aligner.Turn("S1", 5000, 9000, "Vamos falar do PLG.")), turns.getValue());
        verify(pipeline).writeSummary(15L, novo);
        verify(pipeline).index(15L);
        assertFalse(service.status(1L, 15L).running());
        assertFalse(service.status(1L, 15L).failed());
    }

    @Test
    void falhaDeNovoAvisaATelaSemApagarNada() {
        when(summaryService.summarize(anyList(), any(), any())).thenThrow(new LlmException("HTTP 429"));

        service.start(1L, 15L);

        verify(pipeline, never()).writeSummary(anyLong(), any());
        assertTrue(service.status(1L, 15L).failed());
        assertFalse(service.status(1L, 15L).running());
    }

    @Test
    void naoRefazReuniaoQueJaTemResumo() {
        when(summaries.findById(15L)).thenReturn(Optional.of(new Summary(15L, "Resumo bom", List.of(), "m")));
        assertThrows(ConflictException.class, () -> service.start(1L, 15L));
        verify(executor, never()).execute(any());
    }

    @Test
    void naoRefazReuniaoQueAindaNaoTerminou() {
        meeting.setStatus(Meeting.PROCESSING);
        assertThrows(ConflictException.class, () -> service.start(1L, 15L));
    }

    @Test
    void soODonoPodeRefazer() {
        assertThrows(NotFoundException.class, () -> service.start(2L, 15L));
        assertThrows(NotFoundException.class, () -> service.status(2L, 15L));
    }

    @Test
    void semCotaDeIaHojeAvisaEmVezDeTentar() {
        when(quota.llmDeferUntil(anyLong(), anyDouble())).thenReturn(Optional.of(OffsetDateTime.now()));
        assertThrows(TooManyRequestsException.class, () -> service.start(1L, 15L));
        verify(executor, never()).execute(any());
    }

    @Test
    void doisCliquesNaoComecamDuasVezes() {
        doAnswer(i -> null).when(executor).execute(any());   // fica rodando
        service.start(1L, 15L);
        assertTrue(service.start(1L, 15L).running());
        verify(executor, times(1)).execute(any());
    }

    @Test
    void reconheceOAvisoNovoEOAntigo() {
        assertTrue(MeetingPipeline.isSummaryFailed(MeetingPipeline.SUMMARY_FAILED));
        assertTrue(MeetingPipeline.isSummaryFailed(failedSummary.getSummaryMd()));
        assertFalse(MeetingPipeline.isSummaryFailed("Resumo bom"));
        assertFalse(MeetingPipeline.isSummaryFailed(null));
    }
}
