package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WebhookSignerTest {

    @Test
    void bateComOVetorConhecidoDeHmacSha256() {
        // HMAC-SHA256(key="secret", msg="1700000000.{\"a\":1}") calculado de forma independente (openssl)
        String sig = WebhookSigner.hex("secret", 1700000000L, "{\"a\":1}".getBytes(StandardCharsets.UTF_8));
        assertEquals("49f24e537407743fa4a0242bb63b94b9a47ee99cbbe071ccd8a22550ae411686", sig);
        assertEquals(sig, WebhookSigner.hex("secret", 1700000000L, "{\"a\":1}".getBytes(StandardCharsets.UTF_8)));
        assertNotEquals(sig, WebhookSigner.hex("outro", 1700000000L, "{\"a\":1}".getBytes(StandardCharsets.UTF_8)));
        assertNotEquals(sig, WebhookSigner.hex("secret", 1700000001L, "{\"a\":1}".getBytes(StandardCharsets.UTF_8)));
        assertNotEquals(sig, WebhookSigner.hex("secret", 1700000000L, "{\"a\":2}".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void cabecalhoTemTimestampEAssinatura() {
        byte[] body = "x".getBytes(StandardCharsets.UTF_8);
        String h = WebhookSigner.header("s", 42L, body);
        assertEquals("t=42,v1=" + WebhookSigner.hex("s", 42L, body), h);
    }
}
