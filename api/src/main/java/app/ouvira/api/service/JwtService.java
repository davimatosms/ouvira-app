package app.ouvira.api.service;

import app.ouvira.api.model.AppUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    /** 7 dias (#221): o site e a extensão renovam com {@code POST /api/auth/refresh} enquanto o token vale. */
    static final Duration VALIDITY = Duration.ofDays(7);

    private final JwtEncoder encoder;
    private final Clock clock;

    public JwtService(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    public String issue(AppUser user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ouvira")
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("ver", user.getTokenVersion())
                .issuedAt(now)
                .expiresAt(now.plus(VALIDITY))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
