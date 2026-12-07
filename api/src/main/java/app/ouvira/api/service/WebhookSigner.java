package app.ouvira.api.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Assinatura dos webhooks: HMAC-SHA256 de {@code "<timestamp>.<corpo>"} com o segredo do endpoint.
 * Cabeçalho {@code Ouvira-Signature: t=<timestamp>,v1=<hex>}. Quem recebe confere o hash e rejeita
 * timestamps antigos (proteção contra replay).
 */
public final class WebhookSigner {

    private WebhookSigner() {}

    public static String hex(String secret, long timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível.", e);
        }
    }

    public static String header(String secret, long timestamp, byte[] body) {
        return "t=" + timestamp + ",v1=" + hex(secret, timestamp, body);
    }
}
