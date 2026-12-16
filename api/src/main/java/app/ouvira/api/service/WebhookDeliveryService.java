package app.ouvira.api.service;

import app.ouvira.api.model.WebhookDelivery;
import app.ouvira.api.model.WebhookEndpoint;
import app.ouvira.api.provider.UrlGuard;
import app.ouvira.api.provider.WebhookSender;
import app.ouvira.api.repository.WebhookDeliveryRepository;
import app.ouvira.api.repository.WebhookEndpointRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Envia as entregas pendentes, uma por vez. Pega a linha com {@code FOR UPDATE SKIP LOCKED} numa transação
 * curta; o POST roda fora dela. Falha vira nova tentativa com espera crescente (1 min, 5 min, 30 min, 2 h);
 * na quinta falha a entrega fica FAILED. Depois de muitas falhas seguidas o endpoint é desativado.
 */
@Service
public class WebhookDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDeliveryService.class);

    static final int MAX_ATTEMPTS = 5;
    private static final Duration[] BACKOFF = {
            Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2)};
    private static final Duration STUCK_AFTER = Duration.ofMinutes(10);

    private final WebhookDeliveryRepository deliveries;
    private final WebhookEndpointRepository endpoints;
    private final WebhookSender sender;
    private final TokenCipher cipher;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final int disableAfter;

    public WebhookDeliveryService(WebhookDeliveryRepository deliveries, WebhookEndpointRepository endpoints,
                                  WebhookSender sender, TokenCipher cipher, Clock clock,
                                  PlatformTransactionManager txManager,
                                  @Value("${ouvira.webhooks.disable-after-failures:15}") int disableAfter) {
        this.deliveries = deliveries;
        this.endpoints = endpoints;
        this.sender = sender;
        this.cipher = cipher;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.disableAfter = disableAfter;
    }

    /** Espera antes da próxima tentativa, dado quantas já foram feitas (1 = acabou de falhar a primeira). */
    static Duration backoff(int attemptsDone) {
        return BACKOFF[Math.min(Math.max(attemptsDone, 1), BACKOFF.length) - 1];
    }

    /** Devolve true se processou uma entrega (o worker repete até esvaziar). */
    public boolean deliverNext() {
        Long id = tx.execute(status -> {
            recoverStuck();
            return deliveries.lockNext().map(d -> {
                d.setStatus(WebhookDelivery.PROCESSING);
                d.setLockedAt(now());
                d.setAttempts(d.getAttempts() + 1);
                deliveries.save(d);
                return d.getId();
            }).orElse(null);
        });
        if (id == null) return false;
        try {
            deliver(id);
        } catch (RuntimeException e) {
            log.error("Falha inesperada na entrega de webhook {}", id, e);
            tx.executeWithoutResult(s -> deliveries.findById(id).ifPresent(d -> retryOrFail(d, null, "Erro interno ao enviar.", false)));
        }
        return true;
    }

    private void recoverStuck() {
        for (WebhookDelivery d : deliveries.lockStuck(now().minus(STUCK_AFTER))) {
            retryOrFail(d, null, "O envio foi interrompido.", false);
        }
    }

    private void deliver(long id) {
        // dados para enviar, lidos fora do POST
        record Job(WebhookDelivery delivery, WebhookEndpoint endpoint) {}
        Job job = tx.execute(s -> deliveries.findById(id)
                .map(d -> new Job(d, endpoints.findById(d.getEndpointId()).orElse(null))).orElse(null));
        if (job == null) return;
        WebhookDelivery d = job.delivery();
        WebhookEndpoint e = job.endpoint();
        if (e == null || (!e.isActive() && !WebhookService.TEST.equals(d.getEvent()))) {
            tx.executeWithoutResult(s -> deliveries.findById(id).ifPresent(x -> fail(x, null, "Webhook desativado ou apagado.")));
            return;
        }
        String secret;
        try {
            secret = cipher.decrypt(e.getSecretEnc(), WebhookService.context(e.getOwnerId()));
        } catch (GeneralSecurityException | RuntimeException ex) {
            tx.executeWithoutResult(s -> deliveries.findById(id).ifPresent(x -> fail(x, null, "Não foi possível ler o segredo do webhook.")));
            return;
        }

        byte[] body = d.getPayloadJson().getBytes(StandardCharsets.UTF_8);
        long ts = clock.millis() / 1000;
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("User-Agent", "Ouvira-Webhooks/1.0");
        headers.put("Ouvira-Event", d.getEvent());
        headers.put("Ouvira-Delivery", String.valueOf(d.getPublicId()));
        headers.put("Ouvira-Signature", WebhookSigner.header(secret, ts, body));

        Integer code = null;
        String error = null;
        boolean permanent = false;
        try {
            code = sender.post(e.getUrl(), headers, body);
            if (code < 200 || code >= 300) error = "O destino respondeu HTTP " + code + ".";
        } catch (UrlGuard.BlockedAddressException ex) {
            error = "Destino bloqueado: o endereço é interno ou reservado.";
            permanent = true;
        } catch (IOException ex) {
            error = "Falha de conexão: " + shorten(ex.getMessage());
        }

        Integer finalCode = code;
        String finalError = error;
        boolean finalPermanent = permanent;
        tx.executeWithoutResult(s -> deliveries.findById(id).ifPresent(x -> {
            if (finalError == null) success(x, finalCode);
            else retryOrFail(x, finalCode, finalError, finalPermanent);
        }));
    }

    private void success(WebhookDelivery d, Integer code) {
        d.setStatus(WebhookDelivery.SUCCESS);
        d.setLastStatusCode(code);
        d.setLastError(null);
        d.setLockedAt(null);
        d.setDeliveredAt(now());
        deliveries.save(d);
        endpoints.findById(d.getEndpointId()).ifPresent(e -> {
            if (e.getFailureCount() != 0) e.setFailureCount(0);
            endpoints.save(e);
        });
    }

    private void fail(WebhookDelivery d, Integer code, String error) {
        d.setStatus(WebhookDelivery.FAILED);
        d.setLastStatusCode(code);
        d.setLastError(error);
        d.setLockedAt(null);
        deliveries.save(d);
    }

    /** Conta a falha no endpoint (desativa se passou do limite) e reagenda ou desiste. */
    private void retryOrFail(WebhookDelivery d, Integer code, String error, boolean permanent) {
        d.setLastStatusCode(code);
        d.setLastError(error);
        d.setLockedAt(null);
        Optional<WebhookEndpoint> endpoint = endpoints.findById(d.getEndpointId());
        endpoint.ifPresent(e -> {
            e.setFailureCount(e.getFailureCount() + 1);
            if (e.isActive() && e.getFailureCount() >= disableAfter) {
                e.disable("Desativado depois de " + disableAfter + " falhas seguidas.");
                log.warn("Webhook {} desativado por falhas seguidas", e.getId());
            }
            endpoints.save(e);
        });
        if (permanent || d.getAttempts() >= MAX_ATTEMPTS || endpoint.isEmpty()) {
            d.setStatus(WebhookDelivery.FAILED);
        } else {
            d.setStatus(WebhookDelivery.PENDING);
            d.setNextTryAt(now().plus(backoff(d.getAttempts())));
        }
        deliveries.save(d);
    }

    /** Apaga o registro de entregas com mais de {@code days} dias. */
    public int purgeOlderThan(int days) {
        Integer n = tx.execute(s -> deliveries.deleteOlderThan(now().minusDays(days)));
        return n == null ? 0 : n;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private static String shorten(String s) {
        if (s == null) return "sem detalhe";
        return s.length() > 200 ? s.substring(0, 200) : s;
    }
}
