package app.ouvira.api.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Token de descadastro do resumo da semana: {@code <idDoUsuário>.<HMAC-SHA256>} em base64url, assinado com o
 * segredo da API. Não expira (o link de um e-mail antigo continua valendo) e só serve para desligar o resumo
 * da semana daquele usuário, nada mais.
 */
@Component
public class UnsubscribeTokens {

    private static final String PURPOSE = "weekly-unsubscribe:";

    private final SecretKeySpec key;

    public UnsubscribeTokens(@Value("${ouvira.auth.jwt-secret}") String secret) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String issue(long userId) {
        String id = Long.toString(userId);
        return enc(id.getBytes(StandardCharsets.UTF_8)) + "." + enc(sign(id));
    }

    /** O id do usuário, ou vazio se o token estiver malformado ou com assinatura errada. */
    public Optional<Long> verify(String token) {
        if (token == null) return Optional.empty();
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2) return Optional.empty();
        try {
            String id = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            byte[] given = Base64.getUrlDecoder().decode(parts[1]);
            if (!MessageDigest.isEqual(sign(id), given)) return Optional.empty();
            return Optional.of(Long.parseLong(id));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String id) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal((PURPOSE + id).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String enc(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
