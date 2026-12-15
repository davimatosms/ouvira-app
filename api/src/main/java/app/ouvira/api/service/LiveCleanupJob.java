package app.ouvira.api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** De minuto em minuto, fecha as reuniões ao vivo abandonadas (sem trecho novo há um tempo). */
@Component
public class LiveCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(LiveCleanupJob.class);

    private final LiveMeetingService live;
    private final boolean enabled;
    private final int abandonAfterMinutes;

    public LiveCleanupJob(LiveMeetingService live,
                          @Value("${ouvira.live.cleanup-enabled:true}") boolean enabled,
                          @Value("${ouvira.live.abandon-after-minutes:15}") int abandonAfterMinutes) {
        this.live = live;
        this.enabled = enabled;
        this.abandonAfterMinutes = abandonAfterMinutes;
    }

    @Scheduled(initialDelayString = "${ouvira.live.cleanup-initial-delay-ms:60000}",
               fixedDelayString = "${ouvira.live.cleanup-every-ms:60000}")
    public void run() {
        if (!enabled) {
            return;
        }
        try {
            int closed = live.closeAbandoned(abandonAfterMinutes);
            if (closed > 0) {
                log.info("Reuniões ao vivo abandonadas fechadas: {}", closed);
            }
        } catch (RuntimeException e) {
            log.warn("Falha ao fechar reuniões ao vivo abandonadas: {}", e.getMessage());
        }
    }
}
