package app.ouvira.api.config.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** JWT da Ouvira: HS256 com {@code ouvira.auth.jwt-secret} (mínimo 32 caracteres). */
@Configuration
public class JwtConfig {

    private final SecretKey key;

    public JwtConfig(@Value("${ouvira.auth.jwt-secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("ouvira.auth.jwt-secret precisa ter pelo menos 32 caracteres.");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    /**
     * Além de assinatura e validade, confere a versão da sessão (#174) quando {@link TokenVersions} existe
     * (nos testes de controller, sem banco, ele não existe e só a assinatura conta).
     */
    @Bean
    public JwtDecoder jwtDecoder(ObjectProvider<TokenVersions> versions) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        TokenVersions v = versions == null ? null : versions.getIfAvailable();
        if (v != null) {
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), sessionValidator(v)));
        }
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> sessionValidator(TokenVersions versions) {
        OAuth2Error ended = new OAuth2Error("invalid_token", "Sessão encerrada. Entre de novo.", null);
        return jwt -> {
            long userId;
            try {
                userId = Long.parseLong(jwt.getSubject());
            } catch (NumberFormatException e) {
                return OAuth2TokenValidatorResult.failure(ended);
            }
            Object claim = jwt.getClaims().get(TokenVersions.CLAIM);
            int version = claim instanceof Number n ? n.intValue() : 0; // token de antes do #174 conta como 0
            return versions.isCurrent(userId, version) ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(ended);
        };
    }
}
