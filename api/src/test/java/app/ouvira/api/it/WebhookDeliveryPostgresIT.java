package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.WebhookDeliveryResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.model.WebhookDelivery;
import app.ouvira.api.provider.WebhookSender;
import app.ouvira.api.repository.WebhookDeliveryRepository;
import app.ouvira.api.service.TokenCipher;
import app.ouvira.api.service.WebhookDeliveryService;
import app.ouvira.api.service.WebhookService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** A fila de entregas de webhook contra um Postgres de verdade: {@code SKIP LOCKED}, travadas, limpeza e reenvio. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@TestPropertySource(properties = {
        "ouvira.integrations.enc-key=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=", // chave só de teste
        "ouvira.webhooks.enabled=false"        // o agendador não mexe na fila; o teste chama o serviço na mão
})
class WebhookDeliveryPostgresIT extends PostgresIT {

    private static final String PAYLOAD = "{\"id\":\"evt_1\",\"event\":\"meeting.ready\"}";

    @Autowired WebhookDeliveryRepository deliveries;
    @Autowired WebhookDeliveryService deliveryService;
    @Autowired WebhookService webhooks;
    @Autowired TokenCipher cipher;
    @Autowired app.ouvira.api.service.PublicIds ids;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean WebhookSender sender;

    private long endpoint(long dono) {
        String segredo = cipher.encrypt("whsec_teste", "webhook:" + dono);
        return jdbc.queryForObject("""
                INSERT INTO webhook_endpoint (owner_id, url, secret_enc, events)
                VALUES (?, 'https://exemplo.com/hook', ?, 'meeting.ready') RETURNING id
                """, Long.class, dono, segredo);
    }

    private long entrega(long endpoint, String status, String proximaTentativa, String travadaEm, String criadaEm) {
        return jdbc.queryForObject("""
                INSERT INTO webhook_delivery (endpoint_id, event, payload_json, status, next_try_at, locked_at, created_at)
                VALUES (?, 'meeting.ready', ?, ?, now() + CAST(? AS interval),
                        now() + CAST(? AS interval), now() + CAST(? AS interval)) RETURNING id
                """, Long.class, endpoint, PAYLOAD, status, proximaTentativa, travadaEm, criadaEm);
    }

    private long pendente(long endpoint, String proximaTentativa) {
        return entrega(endpoint, "PENDING", proximaTentativa, null, "0 minutes");
    }

    private Optional<Long> proximaNumaTransacao() {
        return new TransactionTemplate(txManager).execute(s -> deliveries.lockNext().map(WebhookDelivery::getId));
    }

    private String status(long id) {
        return jdbc.queryForObject("SELECT status FROM webhook_delivery WHERE id = ?", String.class, id);
    }

    @Test
    void lockNextPegaAVencidaEPulaAFuturaEAsJaResolvidas() {
        long hook = endpoint(novoUsuario("ana@x.com"));
        pendente(hook, "10 minutes");                                   // ainda não venceu
        entrega(hook, "PROCESSING", "-5 minutes", "-1 minute", "0 minutes");
        entrega(hook, "FAILED", "-5 minutes", null, "0 minutes");
        long primeira = pendente(hook, "-2 minutes");
        long segunda = pendente(hook, "-1 minute");

        assertEquals(Optional.of(primeira), proximaNumaTransacao());
        jdbc.update("UPDATE webhook_delivery SET status = 'SUCCESS' WHERE id = ?", primeira);
        assertEquals(Optional.of(segunda), proximaNumaTransacao());
        jdbc.update("UPDATE webhook_delivery SET status = 'SUCCESS' WHERE id = ?", segunda);
        assertEquals(Optional.empty(), proximaNumaTransacao());
    }

    @Test
    void duasTransacoesNaoPegamAMesmaEntrega() {
        long hook = endpoint(novoUsuario("ana@x.com"));
        long primeira = pendente(hook, "-2 minutes");
        long segunda = pendente(hook, "-1 minute");

        long[] daOutra = new long[1];
        Long travada = new TransactionTemplate(txManager).execute(s -> {
            long minha = deliveries.lockNext().orElseThrow().getId();
            // A outra transação roda em outra thread enquanto esta ainda segura a trava.
            daOutra[0] = CompletableFuture.supplyAsync(this::proximaNumaTransacao).join().orElseThrow();
            return minha;
        });

        assertEquals(primeira, travada);
        assertEquals(segunda, daOutra[0]);
    }

    @Test
    void lockStuckSoDevolveAsEmProcessingMaisVelhasQueOCorte() {
        long hook = endpoint(novoUsuario("ana@x.com"));
        long travada = entrega(hook, "PROCESSING", "-30 minutes", "-20 minutes", "0 minutes");
        entrega(hook, "PROCESSING", "-30 minutes", "-1 minute", "0 minutes");   // ainda dentro do prazo
        entrega(hook, "PENDING", "10 minutes", "-20 minutes", "0 minutes");     // não está processando
        entrega(hook, "SUCCESS", "-30 minutes", "-20 minutes", "0 minutes");

        List<Long> ids = new TransactionTemplate(txManager).execute(s -> deliveries
                .lockStuck(OffsetDateTime.now().minusMinutes(10)).stream().map(WebhookDelivery::getId).toList());

        assertEquals(List.of(travada), ids);
    }

    @Test
    void entregaTravadaVoltaParaAFilaNaProximaRodada() {
        long hook = endpoint(novoUsuario("ana@x.com"));
        long travada = entrega(hook, "PROCESSING", "-30 minutes", "-20 minutes", "0 minutes");
        jdbc.update("UPDATE webhook_delivery SET attempts = 1 WHERE id = ?", travada);

        assertFalse(deliveryService.deliverNext()); // recupera a travada, mas ela só vence daqui a 1 minuto

        assertEquals("PENDING", status(travada));
        assertEquals("O envio foi interrompido.",
                jdbc.queryForObject("SELECT last_error FROM webhook_delivery WHERE id = ?", String.class, travada));
        assertTrue(jdbc.queryForObject("SELECT next_try_at > now() FROM webhook_delivery WHERE id = ?",
                Boolean.class, travada));
        assertNull(jdbc.queryForObject("SELECT locked_at FROM webhook_delivery WHERE id = ?",
                OffsetDateTime.class, travada));
    }

    @Test
    void limpezaApagaSoAsEntregasAntigas() {
        long hook = endpoint(novoUsuario("ana@x.com"));
        entrega(hook, "SUCCESS", "-40 days", null, "-40 days");
        entrega(hook, "FAILED", "-31 days", null, "-31 days");
        long recente = entrega(hook, "SUCCESS", "-1 day", null, "-1 day");

        assertEquals(2, deliveryService.purgeOlderThan(30));
        assertEquals(List.of(recente), jdbc.queryForList("SELECT id FROM webhook_delivery", Long.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void falhaReagendaEReenvioCriaEntregaNovaQueChega() throws Exception {
        long dono = novoUsuario("ana@x.com");
        long hook = endpoint(dono);
        long original = pendente(hook, "-1 minute");
        when(sender.post(any(), anyMap(), any())).thenReturn(500);

        // primeira tentativa: o destino responde 500, a entrega volta para a fila com espera
        assertTrue(deliveryService.deliverNext());
        assertEquals("PENDING", status(original));
        assertEquals(Map.of("attempts", 1, "last_status_code", 500), jdbc.queryForMap(
                "SELECT attempts, last_status_code FROM webhook_delivery WHERE id = ?", original));
        assertEquals(1, jdbc.queryForObject("SELECT failure_count FROM webhook_endpoint WHERE id = ?",
                Integer.class, hook));
        assertFalse(deliveryService.deliverNext()); // a próxima tentativa ainda não venceu

        // só uma entrega que falhou pode ser reenviada
        assertThrows(ConflictException.class, () -> webhooks.retry(dono, hook, original));
        jdbc.update("UPDATE webhook_delivery SET status = 'FAILED', attempts = 5 WHERE id = ?", original);

        WebhookDeliveryResponse reenvio = webhooks.retry(dono, hook, original);
        long novaId = jdbc.queryForObject("SELECT id FROM webhook_delivery WHERE public_id = ?", Long.class, reenvio.id());
        assertNotEquals(original, novaId);
        assertEquals("PENDING", reenvio.status());

        when(sender.post(any(), anyMap(), any())).thenReturn(204);
        assertTrue(deliveryService.deliverNext());

        assertEquals("SUCCESS", status(novaId));
        assertEquals("FAILED", status(original)); // a antiga fica como registro
        assertEquals(PAYLOAD, jdbc.queryForObject("SELECT payload_json FROM webhook_delivery WHERE id = ?",
                String.class, novaId));
        assertEquals(0, jdbc.queryForObject("SELECT failure_count FROM webhook_endpoint WHERE id = ?",
                Integer.class, hook));

        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(sender, times(2)).post(eq("https://exemplo.com/hook"), headers.capture(), any());
        Map<String, String> ultimo = headers.getValue();
        assertEquals(String.valueOf(reenvio.id()), ultimo.get("Ouvira-Delivery"));
        assertEquals("meeting.ready", ultimo.get("Ouvira-Event"));
        assertNotNull(ultimo.get("Ouvira-Signature"));
    }

    @Test
    void outraPessoaNaoAlcancaWebhookNemEntregaPeloUuid() {
        long ana = novoUsuario("ana-uuid@x.com");
        long bia = novoUsuario("bia-uuid@x.com");
        long hookDaAna = endpoint(ana);
        long entregaDaAna = entrega(hookDaAna, "FAILED", "0 minutes", null, "0 minutes");
        String hookUuid = jdbc.queryForObject("SELECT public_id::text FROM webhook_endpoint WHERE id = ?", String.class, hookDaAna);
        String entregaUuid = jdbc.queryForObject("SELECT public_id::text FROM webhook_delivery WHERE id = ?", String.class, entregaDaAna);

        // o UUID existe e vira a chave interna, mas a Bia não é a dona: 404 como um id que não existe (#235)
        long hook = ids.webhook(hookUuid);
        long entrega = ids.webhookDelivery(entregaUuid);
        assertThrows(app.ouvira.api.exception.NotFoundException.class, () -> webhooks.deliveries(bia, hook));
        assertThrows(app.ouvira.api.exception.NotFoundException.class, () -> webhooks.test(bia, hook));
        assertThrows(app.ouvira.api.exception.NotFoundException.class, () -> webhooks.retry(bia, hook, entrega));
        assertThrows(app.ouvira.api.exception.NotFoundException.class, () -> webhooks.delete(bia, hook));
        // e o número interno não serve de atalho
        assertThrows(app.ouvira.api.exception.NotFoundException.class, () -> ids.webhook(String.valueOf(hookDaAna)));
        // a dona continua vendo, com o id público na resposta
        assertEquals(entregaUuid, webhooks.deliveries(ana, hook).get(0).id().toString());
    }
}
