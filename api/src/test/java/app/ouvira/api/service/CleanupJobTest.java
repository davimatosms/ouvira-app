package app.ouvira.api.service;

import static org.mockito.Mockito.*;

import app.ouvira.api.repository.LoginCodeRepository;
import app.ouvira.api.repository.TeamInviteRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class CleanupJobTest {

    private final LoginCodeRepository codes = mock(LoginCodeRepository.class);
    private final TeamInviteRepository invites = mock(TeamInviteRepository.class);
    private final Instant agora = Instant.parse("2026-12-15T07:15:00Z");
    private final Clock clock = Clock.fixed(agora, ZoneOffset.UTC);

    @Test
    void apagaCodigosVencidosHaUmDiaEConvitesRecusadosHa30Dias() {
        new CleanupJob(codes, invites, true, clock).run();

        verify(codes).deleteExpiredBefore(Instant.parse("2026-12-14T07:15:00Z"));
        verify(invites).deleteDeclinedBefore(Instant.parse("2026-11-15T07:15:00Z"));
    }

    @Test
    void desligadoNaoApagaNada() {
        new CleanupJob(codes, invites, false, clock).run();

        verifyNoInteractions(codes, invites);
    }

    @Test
    void falhaNoBancoNaoDerrubaOAgendamento() {
        when(codes.deleteExpiredBefore(any())).thenThrow(new IllegalStateException("fora"));

        new CleanupJob(codes, invites, true, clock).run();

        verifyNoInteractions(invites);
    }
}
