package app.ouvira.api.service;

import app.ouvira.api.repository.LoginCodeRepository;
import app.ouvira.api.repository.TeamInviteRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Limpeza diária (#222): códigos de login vencidos há mais de 1 dia e convites de equipe
 * recusados há mais de 30 dias. Não toca na lista de espera nem nos convites do beta.
 */
@Component
public class CleanupJob {

    private static final Logger log = LoggerFactory.getLogger(CleanupJob.class);
    static final Duration LOGIN_CODE_GRACE = Duration.ofDays(1);
    static final Duration DECLINED_INVITE_GRACE = Duration.ofDays(30);

    private final LoginCodeRepository loginCodes;
    private final TeamInviteRepository teamInvites;
    private final boolean enabled;
    private final Clock clock;

    @Autowired
    public CleanupJob(LoginCodeRepository loginCodes, TeamInviteRepository teamInvites,
                      @Value("${ouvira.cleanup.enabled:true}") boolean enabled) {
        this(loginCodes, teamInvites, enabled, Clock.systemUTC());
    }

    CleanupJob(LoginCodeRepository loginCodes, TeamInviteRepository teamInvites, boolean enabled, Clock clock) {
        this.loginCodes = loginCodes;
        this.teamInvites = teamInvites;
        this.enabled = enabled;
        this.clock = clock;
    }

    @Scheduled(cron = "${ouvira.cleanup.cron:0 15 4 * * *}")
    @Transactional
    public void run() {
        if (!enabled) {
            return;
        }
        try {
            Instant now = clock.instant();
            int codes = loginCodes.deleteExpiredBefore(now.minus(LOGIN_CODE_GRACE));
            int invites = teamInvites.deleteDeclinedBefore(now.minus(DECLINED_INVITE_GRACE));
            log.info("Limpeza diária: {} códigos de login e {} convites recusados apagados", codes, invites);
        } catch (RuntimeException e) {
            log.warn("Falha na limpeza diária: {}", e.getMessage());
        }
    }
}
