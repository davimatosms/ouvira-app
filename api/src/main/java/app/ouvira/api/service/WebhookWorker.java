package app.ouvira.api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Agenda o envio dos webhooks (fila no Postgres) e a limpeza do registro de entregas. */
@Component
public class WebhookWorker {

    private static final Logger log = LoggerFactory.getLogger(WebhookWorker.class);
    private static final int BATCH = 20;

    private final WebhookDeliveryService deliveries;
    private final boolean enabled;
    private final int retentionDays;

    public WebhookWorker(WebhookDeliveryService deliveries,
                         @Value("${ouvira.webhooks.enabled:true}") boolean enabled,
                         @Value("${ouvira.webhooks.log-retention-days:30}") int retentionDays) {
        this.deliveries = deliveries;
        this.enabled = enabled;
        this.retentionDays = retentionDays;
    }

    @Scheduled(fixedDelayString = "${ouvira.webhooks.poll-ms:5000}")
    public void poll() {
        if (!enabled) return;
        try {
            for (int i = 0; i < BATCH && deliveries.deliverNext(); i++) {
                // esvazia a fila aos poucos, sem prender o agendador
            }
        } catch (RuntimeException e) {
            log.error("Falha no ciclo dos webhooks", e);
        }
    }

    @Scheduled(cron = "${ouvira.webhooks.purge-cron:0 45 3 * * *}")
    public void purge() {
        if (!enabled) return;
        try {
            int n = deliveries.purgeOlderThan(retentionDays);
            if (n > 0) log.info("{} entregas antigas de webhook apagadas", n);
        } catch (RuntimeException e) {
            log.error("Falha ao limpar entregas de webhook", e);
        }
    }
}
