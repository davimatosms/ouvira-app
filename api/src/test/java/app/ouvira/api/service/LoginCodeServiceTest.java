package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import app.ouvira.api.exception.TooManyRequestsException;
import app.ouvira.api.model.LoginCode;
import app.ouvira.api.repository.LoginCodeRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LoginCodeServiceTest {

    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T12:00:00Z");
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId z) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    private final LoginCodeRepository repo = mock(LoginCodeRepository.class);
    private final EmailSender sender = mock(EmailSender.class);
    private final MutableClock clock = new MutableClock();
    private final List<LoginCode> store = new ArrayList<>();
    private LoginCodeService service;
    private static final String EMAIL = "ana@exemplo.com";

    @BeforeEach
    void setUp() {
        service = new LoginCodeService(repo, sender, clock, "pepper-de-teste", "jwt-secret-ignorado");
        when(repo.save(any(LoginCode.class))).thenAnswer(i -> {
            LoginCode c = i.getArgument(0);
            if (!store.contains(c)) store.add(c);
            return c;
        });
        doAnswer(i -> { store.remove((LoginCode) i.getArgument(0)); return null; }).when(repo).delete(any(LoginCode.class));
        when(repo.findTopByEmailOrderByCreatedAtDesc(anyString())).thenAnswer(i ->
                store.stream().reduce((a, b) -> b));
        when(repo.countByEmailAndCreatedAtAfter(anyString(), any(Instant.class))).thenAnswer(i -> {
            Instant since = i.getArgument(1);
            return store.stream().filter(c -> c.getCreatedAt().isAfter(since)).count();
        });
    }

    private String startAndCaptureCode() {
        service.start(EMAIL);
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(sender, atLeastOnce()).sendLoginCode(eq(EMAIL), code.capture());
        return code.getValue();
    }

    @Test
    void codigoTemSeisDigitosEOBancoGuardaSoOHash() {
        String code = startAndCaptureCode();
        assertThat(code).matches("\\d{6}");
        LoginCode saved = store.get(0);
        assertThat(saved.getCodeHash()).doesNotContain(code).hasSize(64);
        assertThat(saved.getExpiresAt()).isEqualTo(clock.instant().plus(Duration.ofMinutes(10)));
    }

    @Test
    void codigoCorretoValidaUmaVezSo() {
        String code = startAndCaptureCode();
        assertThat(service.verify(EMAIL, code)).isTrue();
        assertThat(service.verify(EMAIL, code)).isFalse();
    }

    @Test
    void codigoExpiraAposDezMinutos() {
        String code = startAndCaptureCode();
        clock.advance(Duration.ofMinutes(10));
        assertThat(service.verify(EMAIL, code)).isFalse();
    }

    @Test
    void bloqueiaAposCincoTentativasErradas() {
        String code = startAndCaptureCode();
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            assertThat(service.verify(EMAIL, wrong)).isFalse();
        }
        assertThat(store.get(0).getAttempts()).isEqualTo(5);
        assertThat(service.verify(EMAIL, code)).isFalse();
    }

    @Test
    void semCodigoPedidoFalha() {
        when(repo.findTopByEmailOrderByCreatedAtDesc(anyString())).thenReturn(Optional.empty());
        assertThat(service.verify(EMAIL, "123456")).isFalse();
    }

    @Test
    void reenvioSoDepoisDeSessentaSegundos() {
        service.start(EMAIL);
        clock.advance(Duration.ofSeconds(59));
        assertThatThrownBy(() -> service.start(EMAIL)).isInstanceOf(TooManyRequestsException.class)
                .hasMessageContaining("1 minuto");
        clock.advance(Duration.ofSeconds(1));
        service.start(EMAIL);
        assertThat(store).hasSize(2);
    }

    @Test
    void maximoDeCincoCodigosPorHora() {
        for (int i = 0; i < 5; i++) {
            service.start(EMAIL);
            clock.advance(Duration.ofSeconds(61));
        }
        assertThatThrownBy(() -> service.start(EMAIL)).isInstanceOf(TooManyRequestsException.class)
                .hasMessageContaining("1 hora");
        verify(sender, times(5)).sendLoginCode(eq(EMAIL), anyString());
    }
}
