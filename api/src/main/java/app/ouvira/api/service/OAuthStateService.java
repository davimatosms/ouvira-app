package app.ouvira.api.service;

import app.ouvira.api.model.IntegrationType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * "state" do OAuth: o callback do Notion e do Slack chega do navegador sem o JWT, então o state assinado
 * (HMAC-SHA256 com o segredo do JWT) é quem diz de que usuário e serviço é a conexão. Vale 10 minutos.
 */
@Service
public class OAuthStateService {

    static final Duration VALIDITY = Duration.ofMinutes(10);

    public record State(long userId, IntegrationType type) {}

    private final byte[] secret;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public OAuthStateService(@Value("${ouvira.auth.jwt-secret}") String secret, Clock clock) {
        this.secret = ("oauth-state:" + secret).getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    /** State de uma conexão de agenda (Google, Outlook): o "tipo" vai com o prefixo CAL_ para não colidir com as integrações. */
    public record RawState(long userId, String kind) {}

    public String issue(long userId, IntegrationType type) {
        return issueRaw(userId, type.name());
    }

    public String issueRaw(long userId, String kind) {
        byte[] nonce = new byte[9];
        random.nextBytes(nonce);
        String payload = userId + "." + kind + "." + (clock.instant().plus(VALIDITY).getEpochSecond()) + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
        String b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return b64 + "." + sign(b64);
    }

    public Optional<State> verify(String state) {
        return verifyRaw(state).flatMap(raw -> {
            try {
                return Optional.of(new State(raw.userId(), IntegrationType.valueOf(raw.kind())));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        });
    }

    public Optional<RawState> verifyRaw(String state) {
        if (state == null) return Optional.empty();
        int dot = state.lastIndexOf('.');
        if (dot <= 0) return Optional.empty();
        String b64 = state.substring(0, dot);
        if (!MessageDigest.isEqual(sign(b64).getBytes(StandardCharsets.UTF_8),
                state.substring(dot + 1).getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(b64), StandardCharsets.UTF_8).split("\\.");
            if (parts.length != 4) return Optional.empty();
            if (clock.instant().getEpochSecond() > Long.parseLong(parts[2])) return Optional.empty();
            return Optional.of(new RawState(Long.parseLong(parts[0]), parts[1]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
