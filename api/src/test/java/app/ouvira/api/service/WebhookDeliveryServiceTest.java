package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.WebhookDelivery;
import app.ouvira.api.model.WebhookEndpoint;
import app.ouvira.api.provider.UrlGuard;
import app.ouvira.api.provider.WebhookSender;
import app.ouvira.api.repository.WebhookDeliveryRepository;
import app.ouvira.api.repository.WebhookEndpointRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;

class WebhookDeliveryServiceTest {

    static final String SECRET = "whsec_teste";

    WebhookDeliveryRepository deliveries = mock(WebhookDeliveryRepository.class);
    WebhookEndpointRepository endpoints = mock(WebhookEndpointRepository.class);
    WebhookSender sender = mock(WebhookSender.class);
    TokenCipher cipher = new TokenCipher(Base64.getEncoder().encodeToString(new byte[32]));
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
    WebhookDeliveryService service;

    WebhookEndpoint endpoint = spy(new WebhookEndpoint(1L, "https://hooks.example/in", null, List.of("meeting.ready")));
    WebhookDelivery delivery = spy(new WebhookDelivery(3L, "meeting.ready", "{\"event\":\"meeting.ready\"}"));

    @BeforeEach
    void setUp() {
        service = new WebhookDeliveryService(deliveries, endpoints, sender, cipher, clock, mock(PlatformTransactionManager.class), 3);
        doReturn(9L).when(delivery).getId();
        doReturn(3L).when(endpoint).getId();
        endpointWithSecret();
        when(deliveries.lockNext()).thenReturn(Optional.of(delivery));
        when(deliveries.findById(9L)).thenReturn(Optional.of(delivery));
        when(deliveries.save(any(WebhookDelivery.class))).thenAnswer(i -> i.getArgument(0));
        when(endpoints.findById(3L)).thenReturn(Optional.of(endpoint));
        when(endpoints.save(any(WebhookEndpoint.class))).thenAnswer(i -> i.getArgument(0));
    }

    private void endpointWithSecret() {
        doReturn(cipher.encrypt(SECRET, WebhookService.context(1L))).when(endpoint).getSecretEnc();
    }

    @Test
    void semEntregaVencidaNaoFazNada() throws Exception {
        when(deliveries.lockNext()).thenReturn(Optional.empty());
        assertFalse(service.deliverNext());
        verifyNoInteractions(sender);
    }

    @Test
    @SuppressWarnings("unchecked")
    void entregaComAssinaturaHmacVerificavel() throws Exception {
        when(sender.post(any(), any(), any())).thenReturn(204);

        assertTrue(service.deliverNext());

        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(sender).post(org.mockito.ArgumentMatchers.eq("https://hooks.example/in"), headers.capture(), body.capture());
        String sig = headers.getValue().get("Ouvira-Signature");
        long ts = Long.parseLong(sig.split(",")[0].substring(2));
        assertEquals(clock.millis() / 1000, ts);
        assertEquals("t=" + ts + ",v1=" + WebhookSigner.hex(SECRET, ts, body.getValue()), sig);
        assertEquals("{\"event\":\"meeting.ready\"}", new String(body.getValue(), StandardCharsets.UTF_8));
        assertEquals("meeting.ready", headers.getValue().get("Ouvira-Event"));
        assertEquals(delivery.getPublicId().toString(), headers.getValue().get("Ouvira-Delivery")); // id público, não a chave interna (#235)
        assertEquals(WebhookDelivery.SUCCESS, delivery.getStatus());
        assertEquals(1, delivery.getAttempts());
        assertNotNull(delivery.getDeliveredAt());
        assertEquals(0, endpoint.getFailureCount());
    }

    @Test
    void falhaReagendaComEsperaCrescente() throws Exception {
        when(sender.post(any(), any(), any())).thenReturn(500);

        service.deliverNext();

        assertEquals(WebhookDelivery.PENDING, delivery.getStatus());
        assertEquals(1, delivery.getAttempts());
        assertEquals(500, delivery.getLastStatusCode());
        assertEquals(OffsetDateTime.now(clock).plusMinutes(1), delivery.getNextTryAt());
        assertEquals(1, endpoint.getFailureCount());
    }

    @Test
    void esperasSaoUmCincoTrintaMinutosEDuasHoras() {
        assertEquals(Duration.ofMinutes(1), WebhookDeliveryService.backoff(1));
        assertEquals(Duration.ofMinutes(5), WebhookDeliveryService.backoff(2));
        assertEquals(Duration.ofMinutes(30), WebhookDeliveryService.backoff(3));
        assertEquals(Duration.ofHours(2), WebhookDeliveryService.backoff(4));
    }

    @Test
    void naQuintaFalhaDesiste() throws Exception {
        delivery.setAttempts(WebhookDeliveryService.MAX_ATTEMPTS - 1);
        when(sender.post(any(), any(), any())).thenThrow(new IOException("timeout"));

        service.deliverNext();

        assertEquals(WebhookDelivery.FAILED, delivery.getStatus());
        assertEquals(5, delivery.getAttempts());
        assertTrue(delivery.getLastError().startsWith("Falha de conexão"));
    }

    @Test
    void destinoInternoFalhaDeVezSemNovaTentativa() throws Exception {
        when(sender.post(any(), any(), any())).thenThrow(new UrlGuard.BlockedAddressException("interno"));

        service.deliverNext();

        assertEquals(WebhookDelivery.FAILED, delivery.getStatus());
        assertEquals(1, delivery.getAttempts());
        assertTrue(delivery.getLastError().contains("bloqueado"));
    }

    @Test
    void desativaOEndpointDepoisDeFalhasSeguidas() throws Exception {
        endpoint.setFailureCount(2); // limite do teste: 3
        when(sender.post(any(), any(), any())).thenReturn(502);

        service.deliverNext();

        assertFalse(endpoint.isActive());
        assertTrue(endpoint.getDisabledReason().contains("3 falhas seguidas"));
    }

    @Test
    void sucessoZeraOContadorDeFalhas() throws Exception {
        endpoint.setFailureCount(2);
        when(sender.post(any(), any(), any())).thenReturn(200);

        service.deliverNext();

        assertEquals(0, endpoint.getFailureCount());
    }

    @Test
    void endpointDesativadoNaoRecebeEntregasPendentes() throws Exception {
        endpoint.disable("Desativado por você.");

        service.deliverNext();

        verifyNoInteractions(sender);
        assertEquals(WebhookDelivery.FAILED, delivery.getStatus());
    }

    @Test
    void redirecionamentoContaComoFalha() throws Exception {
        when(sender.post(any(), any(), any())).thenReturn(302);

        service.deliverNext();

        assertEquals(WebhookDelivery.PENDING, delivery.getStatus());
        assertEquals("O destino respondeu HTTP 302.", delivery.getLastError());
    }
}
