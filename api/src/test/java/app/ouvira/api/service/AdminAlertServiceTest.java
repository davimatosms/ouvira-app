package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class AdminAlertServiceTest {

    static final Instant T0 = Instant.parse("2026-12-02T12:00:00Z");

    /** Relógio que dá para avançar. */
    static class MutableClock extends Clock {
        Instant now = T0;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    EmailSender email = mock(EmailSender.class);
    MutableClock clock = new MutableClock();
    AdminAlertService alerts = new AdminAlertService(email, clock, "admin@ouvira.app", Duration.ofHours(6));

    @Test
    void mesmoAlertaNaJanelaSaiUmaVezSo() {
        assertThat(alerts.alert("job-failed:INTERNAL", "Job falhou", "1")).isTrue();
        clock.now = T0.plus(Duration.ofHours(5));
        assertThat(alerts.alert("job-failed:INTERNAL", "Job falhou", "2")).isFalse();

        verify(email, times(1)).sendAdminAlert("admin@ouvira.app", "Job falhou", "1");
    }

    @Test
    void depoisDaJanelaSaiDeNovo() {
        alerts.alert("k", "s", "b");
        clock.now = T0.plus(Duration.ofHours(6));
        assertThat(alerts.alert("k", "s", "b")).isTrue();
        verify(email, times(2)).sendAdminAlert(any(), any(), any());
    }

    @Test
    void chavesDiferentesNaoSeSuprimem() {
        alerts.alert("job-failed:INTERNAL", "s", "b");
        alerts.alert("job-failed:SUMMARY_FAILED", "s", "b");
        verify(email, times(2)).sendAdminAlert(any(), any(), any());
    }

    @Test
    void semAdminEmailSoLogaEFalhaDeEnvioNaoPropaga() {
        AdminAlertService semEmail = new AdminAlertService(email, clock, " ", Duration.ofHours(6));
        assertThat(semEmail.alert("k", "s", "b")).isTrue();
        verifyNoInteractions(email);

        doThrow(new RuntimeException("smtp fora")).when(email).sendAdminAlert(any(), any(), any());
        assertThat(alerts.alert("k2", "s", "b")).isTrue();
    }
}
