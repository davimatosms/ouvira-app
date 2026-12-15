package app.ouvira.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.ouvira.api.exception.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class UploadRateLimitInterceptorTest {

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-15T10:00:00Z"));
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    };

    private static MockHttpServletRequest post(String user) {
        var r = new MockHttpServletRequest("POST", "/api/meetings");
        r.setUserPrincipal(() -> user);
        return r;
    }

    private boolean send(UploadRateLimitInterceptor i, MockHttpServletRequest r) {
        return i.preHandle(r, new MockHttpServletResponse(), null);
    }

    @Test
    void passaDoLimiteDoMinutoDa429ComTempoDeEspera() {
        var i = new UploadRateLimitInterceptor(5, 30, clock);
        now.set(Instant.parse("2026-12-15T10:00:20Z"));
        for (int k = 0; k < 5; k++) assertThat(send(i, post("1"))).isTrue();

        assertThatThrownBy(() -> send(i, post("1")))
                .isInstanceOf(TooManyRequestsException.class)
                .hasMessageContaining("muitos áudios")
                .satisfies(e -> assertThat(((TooManyRequestsException) e).getRetryAfterSec()).isEqualTo(40));
    }

    @Test
    void outroUsuarioTemSeuProprioLimite() {
        var i = new UploadRateLimitInterceptor(1, 30, clock);
        send(i, post("1"));
        assertThat(send(i, post("2"))).isTrue();
    }

    @Test
    void novoMinutoLiberaMasOTetoDaHoraSegura() {
        var i = new UploadRateLimitInterceptor(5, 7, clock);
        for (int k = 0; k < 5; k++) send(i, post("1"));
        now.set(now.get().plus(Duration.ofMinutes(1)));
        send(i, post("1"));
        send(i, post("1"));

        assertThatThrownBy(() -> send(i, post("1")))
                .isInstanceOf(TooManyRequestsException.class)
                .satisfies(e -> assertThat(((TooManyRequestsException) e).getRetryAfterSec()).isEqualTo(3_540));

        now.set(Instant.parse("2026-12-15T11:00:00Z"));
        assertThat(send(i, post("1"))).isTrue();
    }

    @Test
    void envioBarradoNaoGastaAJanelaDaHora() {
        var i = new UploadRateLimitInterceptor(1, 2, clock);
        send(i, post("1"));
        for (int k = 0; k < 3; k++) {
            assertThatThrownBy(() -> send(i, post("1"))).isInstanceOf(TooManyRequestsException.class);
        }
        now.set(now.get().plus(Duration.ofMinutes(1)));
        assertThat(send(i, post("1"))).isTrue();
    }

    @Test
    void listagemComGetNaoConta() {
        var i = new UploadRateLimitInterceptor(1, 1, clock);
        var get = new MockHttpServletRequest("GET", "/api/meetings");
        get.setUserPrincipal(() -> "1");
        for (int k = 0; k < 10; k++) assertThat(send(i, get)).isTrue();
        assertThat(send(i, post("1"))).isTrue();
    }
}
