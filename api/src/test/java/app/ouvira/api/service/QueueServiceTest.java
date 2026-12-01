package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.JobQueueRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class QueueServiceTest {

    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    // 29/11/2026 11:30 em São Paulo
    static final Instant NOW = Instant.parse("2026-11-29T14:30:00Z");
    static final OffsetDateTime NEXT_HOUR = OffsetDateTime.parse("2026-11-29T15:00:00Z");
    static final OffsetDateTime NEXT_DAY = OffsetDateTime.parse("2026-11-30T00:00:00Z");

    static GroqQuotaService.Remaining remaining(long hourLeft, long dayLeft) {
        return new GroqQuotaService.Remaining(hourLeft, dayLeft, 7200, 28800, NEXT_HOUR, NEXT_DAY);
    }

    @Test
    void cabeAgoraDizAlgunsMinutos() {
        Instant eta = QueueService.forecast(NOW, 1800, remaining(7000, 20000));
        assertEquals("em alguns minutos", QueueService.text(NOW, eta, SP));
    }

    @Test
    void horaCheiaEsperaAProximaHora() {
        Instant eta = QueueService.forecast(NOW, 3600, remaining(0, 20000));
        assertEquals(NEXT_HOUR.toInstant(), eta);
        assertEquals("em cerca de 1 hora", QueueService.text(NOW, eta, SP));
    }

    @Test
    void horaCheiaComMaisDeUmaHoraNaFrente() {
        Instant eta = QueueService.forecast(NOW, 15000, remaining(0, 20000)); // 3 horas de cota
        assertEquals(NEXT_HOUR.toInstant().plusSeconds(7200), eta);
        assertEquals("em cerca de 3 horas", QueueService.text(NOW, eta, SP));
    }

    @Test
    void diaCheioVaiParaHojeANoite() {
        Instant eta = QueueService.forecast(NOW, 3600, remaining(0, 0));
        assertEquals(NEXT_DAY.toInstant(), eta); // 21:00 em São Paulo
        assertEquals("hoje à noite", QueueService.text(NOW, eta, SP));
    }

    @Test
    void doisDiasDeFilaDizAmanha() {
        Instant eta = QueueService.forecast(NOW, 30000, remaining(0, 0)); // 28.8k no dia 1, 1.2k no dia 2
        assertEquals(NEXT_DAY.toInstant().plusSeconds(86400), eta);
        assertEquals("amanhã à noite", QueueService.text(NOW, eta, SP));
    }

    @Test
    void textosPorFaixa() {
        assertEquals("em cerca de 1 hora", QueueService.text(NOW, NOW.plusSeconds(3000), SP));
        Instant tomorrowEarly = Instant.parse("2026-11-30T09:00:00Z"); // 06:00 em SP
        assertEquals("amanhã cedo", QueueService.text(NOW, tomorrowEarly, SP));
        Instant tonight = Instant.parse("2026-11-30T00:30:00Z"); // 21:30
        assertEquals("hoje à noite", QueueService.text(NOW, tonight, SP));
    }

    @Test
    void infoUsaPosicaoEPrevisaoReais() {
        JobQueueRepository jobs = mock(JobQueueRepository.class);
        GroqQuotaService quota = mock(GroqQuotaService.class);
        when(quota.remaining()).thenReturn(remaining(0, 0));
        when(jobs.countAhead(9L)).thenReturn(2L);
        when(jobs.sumAudioSecondsAhead(eq(9L), anyInt())).thenReturn(4000L);
        QueueService service = new QueueService(jobs, quota, Clock.fixed(NOW, ZoneId.of("UTC")), "America/Sao_Paulo", 1800);
        Job job = spy(new Job(1L, "a.mp3"));
        doReturn(9L).when(job).getId();
        job.setAudioSeconds(600);
        // run_after padrão é o relógio real; fixa no mesmo "agora" do teste para não depender da data
        job.setRunAfter(OffsetDateTime.ofInstant(NOW, ZoneId.of("UTC")));
        Meeting m = spy(new Meeting(1L, "T", "geral", "upload"));
        doReturn(1L).when(m).getId();

        QueueResponse r = service.info(m, job);

        assertEquals(3, r.queuePosition());
        assertEquals("hoje à noite", r.etaText());
    }
}
