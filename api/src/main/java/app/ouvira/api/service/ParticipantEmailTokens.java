package app.ouvira.api.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Token do link de descadastro do e-mail para participantes (#317): {@code <e-mail>.<HMAC-SHA256>} em base64url,
 * assinado com o segredo da API e com um propósito próprio, para não valer como token do resumo da semana.
 * Não expira: o link de um e-mail antigo continua funcionando.
 */
@Component
public class ParticipantEmailTokens {

    private static final String PURPOSE = "participant-unsubscribe:";

    private final SecretKeySpec key;

    public ParticipantEmailTokens(@Value("${ouvira.auth.jwt-secret}") String secret) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** Minúsculo e sem espaços nas pontas: a forma usada no token e no hash. */
    public static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public String issue(String email) {
        String e = normalize(email);
        if (e.isEmpty()) throw new IllegalArgumentException("e-mail vazio");
        return enc(e.getBytes(StandardCharsets.UTF_8)) + "." + enc(sign(e));
    }

    /** O e-mail normalizado, ou vazio se o token estiver malformado ou com assinatura errada. */
    public Optional<String> verify(String token) {
        if (token == null || token.length() > 600) return Optional.empty();
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2) return Optional.empty();
        try {
            String email = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            byte[] given = Base64.getUrlDecoder().decode(parts[1]);
            if (email.isEmpty() || !MessageDigest.isEqual(sign(email), given)) return Optional.empty();
            return Optional.of(email);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String email) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal((PURPOSE + email).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String enc(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
