package app.ouvira.api.service;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.dto.AdminWaitlistResponse;
import app.ouvira.api.repository.AdminWaitlistRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;

/** A lista de espera para o painel do admin, em páginas. */
@Service
public class AdminWaitlistService {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 200;

    private final AdminWaitlistRepository repo;
    private final AdminAccess admins;
    private final Clock clock;

    public AdminWaitlistService(AdminWaitlistRepository repo, AdminAccess admins, Clock clock) {
        this.repo = repo;
        this.admins = admins;
        this.clock = clock;
    }

    public AdminWaitlistResponse page(Integer limitParam, Integer offsetParam) {
        int limit = limitParam == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limitParam, MAX_LIMIT));
        int offset = offsetParam == null ? 0 : Math.max(0, offsetParam);
        var team = admins.baseEmails();
        var entries = repo.page(team, OffsetDateTime.now(clock), limit, offset).stream()
                .map(r -> new AdminWaitlistResponse.Entry(r.id(), r.email(), r.source(), r.utmMedium(), r.utmCampaign(),
                        r.referrer(), instant(r.createdAt()), instant(r.confirmedAt()), r.team(), r.inviteStatus(), r.referrals()))
                .toList();
        var bySource = repo.bySource(team).stream()
                .map(c -> new AdminWaitlistResponse.SourceCount(c.source(), c.total(), c.confirmed()))
                .toList();
        return new AdminWaitlistResponse(repo.count(), limit, offset, entries, bySource);
    }

    private static java.time.Instant instant(OffsetDateTime t) {
        return t == null ? null : t.toInstant();
    }
}
