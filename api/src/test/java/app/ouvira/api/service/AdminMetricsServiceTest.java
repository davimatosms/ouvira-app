package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.repository.AdminMetricsRepository;
import app.ouvira.api.repository.AdminMetricsRepository.DayCounts;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AdminMetricsServiceTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T15:00:00Z"), ZoneOffset.UTC);

    AdminMetricsRepository repo = mock(AdminMetricsRepository.class);
    GroqQuotaService quota = mock(GroqQuotaService.class);
    AdminMetricsService service = new AdminMetricsService(repo, quota, new AdminAccess("davi@x.com"), CLOCK);

    @Test
    void percentilPorPostoMaisProximo() {
        List<Double> v = List.of(10.0, 20.0, 30.0, 40.0, 100.0);
        assertEquals(30.0, AdminMetricsService.percentile(v, 50));
        assertEquals(100.0, AdminMetricsService.percentile(v, 95));
        assertNull(AdminMetricsService.percentile(List.of(), 50));
    }

    @Test
    void taxaDeSucessoIgnoraReuniaoEmAndamento() {
        assertEquals(0.75, AdminMetricsService.successRate(3, 1));
        assertNull(AdminMetricsService.successRate(0, 0));
    }

    @Test
    void serieDiariaPreencheDiasSemMovimentoComZero() {
        LocalDate first = LocalDate.parse("2026-12-10");
        var out = AdminMetricsService.daily(first, 3, List.of(new DayCounts(LocalDate.parse("2026-12-11"), 4, 3, 1)),
                Map.of(LocalDate.parse("2026-12-12"), 2L));
        assertEquals(3, out.size());
        assertEquals(0, out.get(0).meetingsCreated());
        assertEquals(4, out.get(1).meetingsCreated());
        assertEquals(1, out.get(1).meetingsFailed());
        assertEquals(2, out.get(2).newUsers());
    }

    @Test
    void agregaTudoNaJanela() {
        when(quota.remaining()).thenReturn(new GroqQuotaService.Remaining(100, 28000, 7200, 28800,
                OffsetDateTime.now(CLOCK), OffsetDateTime.now(CLOCK)));
        when(repo.meetingsByStatus(any())).thenReturn(Map.of("DONE", 3L, "FAILED", 1L));
        when(repo.countMeetings(any())).thenReturn(4L);
        when(repo.processingSeconds(any())).thenReturn(List.of(60.0, 120.0));
        when(repo.doneAudioSeconds(any())).thenReturn(List.of(600, 1200, 1800));
        when(repo.countQueuedJobs()).thenReturn(2L);
        when(repo.oldestQueuedJob()).thenReturn(OffsetDateTime.parse("2026-12-12T14:58:00Z"));
        when(repo.avgFeedbackRating(any())).thenReturn(4.333);
        when(repo.waitlist(any())).thenReturn(new AdminMetricsRepository.WaitlistCounts(0, 0, null));

        var r = service.metrics(7);

        assertEquals(7, r.days());
        assertEquals(Instant.parse("2026-12-06T00:00:00Z"), r.from());
        assertEquals(7, r.daily().size());
        assertEquals(0.75, r.meetings().successRate());
        assertEquals(90.0, r.processing().avgSeconds());
        assertEquals(20.0, r.processing().avgAudioMinutes());
        assertEquals(2, r.processing().queuedJobs());
        assertEquals(120L, r.processing().oldestQueuedSeconds());
        assertEquals(60.0, r.usage().audioMinutes());
        assertEquals(800, r.usage().groqAudioSecondsToday());
        assertEquals(28800, r.usage().groqAudioDailyQuotaSeconds());
        assertEquals(4.33, r.feedback().avgRating());
    }

    @Test
    void listaDeEsperaSemOsAdmins() {
        when(quota.remaining()).thenReturn(new GroqQuotaService.Remaining(0, 0, 0, 0, OffsetDateTime.now(CLOCK), OffsetDateTime.now(CLOCK)));
        when(repo.waitlist(java.util.Set.of("davi@x.com"))).thenReturn(
                new AdminMetricsRepository.WaitlistCounts(5, 3, OffsetDateTime.parse("2026-12-12T11:40:00Z")));

        var w = service.metrics(7).waitlist();

        assertEquals(5, w.total());
        assertEquals(3, w.external());
        assertEquals(Instant.parse("2026-12-12T11:40:00Z"), w.lastExternalAt());
    }

    @Test
    void padraoSeteDiasEForaDoLimiteDa400() {
        when(repo.waitlist(any())).thenReturn(new AdminMetricsRepository.WaitlistCounts(0, 0, null));
        when(quota.remaining()).thenReturn(new GroqQuotaService.Remaining(0, 0, 0, 0, OffsetDateTime.now(CLOCK), OffsetDateTime.now(CLOCK)));
        assertEquals(7, service.metrics(null).days());
        assertThrows(BadRequestException.class, () -> service.metrics(0));
        assertThrows(BadRequestException.class, () -> service.metrics(91));
    }
}
