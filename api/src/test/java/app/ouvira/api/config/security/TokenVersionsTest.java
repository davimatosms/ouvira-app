package app.ouvira.api.config.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import app.ouvira.api.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class TokenVersionsTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final AtomicLong millis = new AtomicLong(1_000_000);
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(millis.get()); }
    };
    private final TokenVersions versions = new TokenVersions(users, clock);

    @Test
    void mesmaVersaoValeEOutraNao() {
        when(users.findTokenVersion(7)).thenReturn(Optional.of(2));
        assertThat(versions.isCurrent(7, 2)).isTrue();
        assertThat(versions.isCurrent(7, 1)).isFalse();
    }

    @Test
    void contaQueNaoExisteMaisNaoVale() {
        when(users.findTokenVersion(7)).thenReturn(Optional.empty());
        assertThat(versions.isCurrent(7, 0)).isFalse();
    }

    @Test
    void guardaAVersaoPorUmTempoEDepoisLeDeNovo() {
        when(users.findTokenVersion(7)).thenReturn(Optional.of(0));
        versions.isCurrent(7, 0);
        versions.isCurrent(7, 0);
        verify(users, times(1)).findTokenVersion(7);

        millis.addAndGet(TokenVersions.TTL_MS + 1);
        versions.isCurrent(7, 0);
        verify(users, times(2)).findTokenVersion(7);
    }

    @Test
    void subirAVersaoDerrubaOTokenNaHora() {
        when(users.findTokenVersion(7)).thenReturn(Optional.of(0), Optional.of(1));
        assertThat(versions.isCurrent(7, 0)).isTrue();

        versions.bump(7);

        verify(users).bumpTokenVersion(7);
        assertThat(versions.isCurrent(7, 0)).isFalse();
        assertThat(versions.isCurrent(7, 1)).isTrue();
    }

    @Test
    void tokenSemVersaoContaComoZero() {
        when(users.findTokenVersion(7)).thenReturn(Optional.of(0));
        var validator = JwtConfig.sessionValidator(versions);

        assertThat(validator.validate(jwt(Map.of("sub", "7"))).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(Map.of("sub", "7", "ver", 0))).hasErrors()).isFalse();
    }

    @Test
    void tokenComVersaoAntigaFalhaComMensagemEmPortugues() {
        when(users.findTokenVersion(7)).thenReturn(Optional.of(3));
        var result = JwtConfig.sessionValidator(versions).validate(jwt(Map.of("sub", "7", "ver", 2)));

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).first().satisfies(e -> {
            assertThat(e.getErrorCode()).isEqualTo("invalid_token");
            assertThat(e.getDescription()).isEqualTo("Sessão encerrada. Entre de novo.");
        });
    }

    @Test
    void sujeitoQueNaoEUmIdFalha() {
        assertThat(JwtConfig.sessionValidator(versions).validate(jwt(Map.of("sub", "ana"))).hasErrors()).isTrue();
        verifyNoInteractions(users);
    }

    private static Jwt jwt(Map<String, Object> claims) {
        var b = Jwt.withTokenValue("t").header("alg", "HS256");
        claims.forEach(b::claim);
        return b.build();
    }
}
