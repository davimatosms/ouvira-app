package app.ouvira.api.service;

import static org.mockito.Mockito.*;

import app.ouvira.api.repository.UserUsageRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class UsageServiceTest {

    UserUsageRepository repo = mock(UserUsageRepository.class);

    private UsageService at(String instant) {
        return new UsageService(repo, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC), "America/Sao_Paulo");
    }

    @Test
    void zeraOMesNoPrimeiroDiaUsandoOFusoLocal() {
        // 01/12 02:00 UTC ainda é 30/11 em São Paulo
        at("2026-12-01T02:00:00Z").resetIfNewMonth(5L);
        verify(repo).resetIfNewMonth(5L, LocalDate.of(2026, 11, 1));
        // 01/12 04:00 UTC já é dia 1º em São Paulo
        at("2026-12-01T04:00:00Z").resetIfNewMonth(5L);
        verify(repo).resetIfNewMonth(5L, LocalDate.of(2026, 12, 1));
    }

    @Test
    void leituraEGravacaoDoMesZeramPrimeiro() {
        UsageService s = at("2026-12-15T12:00:00Z");
        when(repo.secondsUsed(5L)).thenReturn(0L);
        s.secondsUsedThisMonth(5L);
        s.addSeconds(5L, 60);
        var order = inOrder(repo);
        order.verify(repo).resetIfNewMonth(5L, LocalDate.of(2026, 12, 1));
        order.verify(repo).secondsUsed(5L);
        order.verify(repo).resetIfNewMonth(5L, LocalDate.of(2026, 12, 1));
        order.verify(repo).addSeconds(5L, 60);
    }

    @Test
    void diaLocalComecaNaMeiaNoiteDeSaoPaulo() {
        at("2026-11-29T14:30:00Z").secondsEnqueuedToday(5L);
        verify(repo).secondsEnqueuedSince(eq(5L), eq(java.time.OffsetDateTime.parse("2026-11-29T00:00:00-03:00")));
    }

    @Test
    void diaDeUmaReuniaoContaSoAJanelaQueleDia() {
        var inicio = java.time.OffsetDateTime.parse("2026-11-29T00:00:00-03:00");
        when(repo.secondsEnqueuedSince(5L, inicio)).thenReturn(900L);
        when(repo.secondsEnqueuedSince(5L, inicio.plusDays(1))).thenReturn(300L);
        // 03:00 UTC é a meia-noite de 29/11 em São Paulo
        org.junit.jupiter.api.Assertions.assertEquals(600L,
                at("2026-11-28T23:00:00Z").secondsEnqueuedOn(5L, java.time.OffsetDateTime.parse("2026-11-29T03:00:00Z")));
    }
}
