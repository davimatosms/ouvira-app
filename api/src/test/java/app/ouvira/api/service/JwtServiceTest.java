package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;

import app.ouvira.api.config.security.JwtConfig;
import app.ouvira.api.model.AppUser;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtServiceTest {

    @Test
    void emiteHs256ComSubEEmailEValidade30Dias() throws Exception {
        JwtConfig cfg = new JwtConfig(java.util.UUID.randomUUID() + "-" + java.util.UUID.randomUUID());
        Clock clock = Clock.systemUTC();
        JwtService service = new JwtService(cfg.jwtEncoder(), clock);
        AppUser user = new AppUser("ana@exemplo.com");
        Field id = AppUser.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(user, 42L);

        Jwt jwt = cfg.jwtDecoder(null).decode(service.issue(user));

        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("ana@exemplo.com");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofDays(30));
        assertThat(jwt.getHeaders().get("alg")).isEqualTo("HS256");
        assertThat(((Number) jwt.getClaims().get("ver")).intValue()).isZero();
    }
}
