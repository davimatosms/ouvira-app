package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.GroqUsage;
import app.ouvira.api.model.Job;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.GroqUsageRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class GroqQuotaServiceTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T14:30:00Z"), ZoneOffset.UTC);
    static final OffsetDateTime HOUR = OffsetDateTime.parse("2026-11-29T14:00:00Z");
    static final OffsetDateTime DAY = OffsetDateTime.parse("2026-11-29T00:00:00Z");

    GroqUsageRepository repo = mock(GroqUsageRepository.class);
    AudioConverter converter = mock(AudioConverter.class);
    AudioStorage storage = mock(AudioStorage.class);
    GroqQuotaAlert alert = mock(GroqQuotaAlert.class);
    GroqQuotaService quota;

    @BeforeEach
    void setUp() {
        quota = new GroqQuotaService(repo, alert, storage, converter, CLOCK, 7200, 28800, 200000, 5, 3000);
        when(repo.find(anyString(), anyString(), any())).thenReturn(GroqUsage.EMPTY);
    }

    private Job job(int seconds) {
        Job j = new Job(1L, "a.mp3");
        j.setAudioSeconds(seconds);
        return j;
    }

    @Test
    void perguntarReservaParteDaCotaDiariaParaOsResumos() {
        assertTrue(quota.llmDeferUntil(3000, 0.8).isEmpty());
        when(repo.find("LLM", "DAY", DAY)).thenReturn(new GroqUsage(0, 50, 158000, null, null)); // 158k + 3k > 160k
        assertEquals(Optional.of(DAY.plusDays(1)), quota.llmDeferUntil(3000, 0.8));
    }

    @Test
    void reunioesAoVivoReservamParteDaHoraParaElas() {
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(new GroqUsage(5000, 3, 0, null, null));
        assertTrue(quota.deferUntil(job(600)).isEmpty()); // 5000 + 600 <= 7200
        when(repo.countLiveMeetings()).thenReturn(2L); // reserva 2 × 900 s
        assertEquals(Optional.of(HOUR.plusHours(1)), quota.deferUntil(job(600))); // 5600 > 5400
        when(repo.countLiveMeetings()).thenReturn(50L); // reserva nunca passa de metade da hora
        assertEquals(Optional.of(HOUR.plusHours(1)), quota.deferUntil(job(3600))); // limite 3600, já usou 5000
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(GroqUsage.EMPTY);
        assertTrue(quota.deferUntil(job(3600)).isEmpty());
    }

    @Test
    void transcricaoAoVivoUsaALimiteInteiroEParaQuandoACotaAcaba() {
        when(repo.countLiveMeetings()).thenReturn(4L);
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(new GroqUsage(7100, 3, 0, null, null));
        assertTrue(quota.liveAllowed(32));
        assertFalse(quota.liveAllowed(120));
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(new GroqUsage(0, 3, 0, 0L, null)); // a Groq zerou os pedidos
        assertFalse(quota.liveAllowed(32));
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(GroqUsage.EMPTY);
        when(repo.find("STT", "DAY", DAY)).thenReturn(new GroqUsage(28790, 9, 0, null, null));
        assertFalse(quota.liveAllowed(32));
    }

    @Test
    void cabeNaJanelaNaoAdia() {
        assertTrue(quota.deferUntil(job(3600)).isEmpty());
    }

    @Test
    void horaCheiaAdiaParaOInicioDaProximaHora() {
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(new GroqUsage(5000, 3, 0, null, null));
        assertEquals(Optional.of(HOUR.plusHours(1)), quota.deferUntil(job(3600)));
    }

    @Test
    void diaCheioAdiaParaOProximoDia() {
        when(repo.find("STT", "DAY", DAY)).thenReturn(new GroqUsage(27000, 9, 0, null, null));
        assertEquals(Optional.of(DAY.plusDays(1)), quota.deferUntil(job(3600)));
    }

    @Test
    void tokensDoDiaEsgotadosAdiaParaOProximoDia() {
        when(repo.find("LLM", "DAY", DAY)).thenReturn(new GroqUsage(0, 20, 195000, null, null));
        assertEquals(Optional.of(DAY.plusDays(1)), quota.deferUntil(job(1800))); // ~12k tokens
    }

    @Test
    void headerComZeroRequisicoesRestantesAdia() {
        when(repo.find("LLM", "DAY", DAY)).thenReturn(new GroqUsage(0, 1000, 10, 0L, 100L));
        assertEquals(Optional.of(DAY.plusDays(1)), quota.deferUntil(job(60)));
    }

    @Test
    void jobMaiorQueAJanelaInteiraEsperaEla_esvaziar() {
        assertTrue(quota.deferUntil(job(9000)).isEmpty());
        when(repo.find("STT", "HOUR", HOUR)).thenReturn(new GroqUsage(10, 1, 0, null, null));
        assertEquals(Optional.of(HOUR.plusHours(1)), quota.deferUntil(job(9000)));
    }

    @Test
    void semDuracaoMedidaNaoAdia() {
        Job j = new Job(1L, "a.mp3");
        when(converter.durationSec(any())).thenThrow(new IllegalStateException("sem ffprobe"));
        assertTrue(quota.deferUntil(j).isEmpty());
    }

    @Test
    void registraAudioNasDuasJanelasComHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.add("x-ratelimit-remaining-requests", "1999");
        h.add("x-ratelimit-remaining-tokens", "7000");
        quota.recordAudio(120, h);
        verify(repo).add("STT", "HOUR", HOUR, 120, 1, 0, 1999L, 7000L);
        verify(repo).add("STT", "DAY", DAY, 120, 1, 0, 1999L, 7000L);
    }

    @Test
    void registraTokensDoLlm() {
        quota.recordTokens(4200, new HttpHeaders());
        verify(repo).add("LLM", "DAY", DAY, 0, 1, 4200, null, null);
    }

    @Test
    void falhaNoLivroNaoPropaga() {
        doThrow(new RuntimeException("banco fora")).when(repo).add(any(), any(), any(), anyInt(), anyInt(), anyLong(), any(), any());
        assertDoesNotThrow(() -> quota.recordAudio(10, new HttpHeaders()));
    }

    @Test
    void registroConfereOAlertaComOAcumuladoDoDia() {
        GroqUsage day = new GroqUsage(25000, 40, 0, null, null);
        when(repo.find("STT", "DAY", DAY)).thenReturn(day);
        quota.recordAudio(60, new HttpHeaders());
        verify(alert).check("STT", day);
    }
}
