package app.ouvira.api.service;

import app.ouvira.api.provider.TranscriptsForgotten;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.config.security.TokenVersions;
import app.ouvira.api.dto.MeResponse;
import app.ouvira.api.dto.PreferencesRequest;
import app.ouvira.api.dto.PreferencesResponse;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final AppUserRepository users;
    private final UsageService usage;
    private final PlanService plans;

    private final AudioService audio;
    private final AdminAccess admins;
    private final TokenVersions sessions;
    private final BillingService billing;
    private final int dailyMinutes;

    public UserService(AppUserRepository users, UsageService usage, AudioService audio, PlanService plans,
                       AdminAccess admins, TokenVersions sessions, BillingService billing,
                       @Value("${ouvira.limits.daily-minutes-per-user:120}") int dailyMinutes) {
        this.dailyMinutes = dailyMinutes;
        this.users = users;
        this.audio = audio;
        this.usage = usage;
        this.plans = plans;
        this.admins = admins;
        this.sessions = sessions;
        this.billing = billing;
    }

    public MeResponse me(long userId) {
        usage.resetIfNewMonth(userId);
        return me(find(userId), userId);
    }

    private MeResponse me(AppUser user, long userId) {
        return MeResponse.of(user, plans.monthlyMinutes(userId), usage.secondsEnqueuedToday(userId), dailyMinutes,
                admins.isAdmin(user.getEmail()));
    }

    /** Marca as boas-vindas como vistas (idempotente: guarda só a primeira vez). */
    @Transactional
    public void completeOnboarding(long userId) {
        AppUser user = find(userId);
        if (user.getOnboardedAt() == null) {
            user.setOnboardedAt(java.time.Instant.now());
            users.save(user);
        }
    }

    @Transactional
    public MeResponse rename(long userId, String name) {
        AppUser user = find(userId);
        user.setName(name.trim());
        return me(users.save(user), userId);
    }

    @Transactional
    public MeResponse setNotifyEmail(long userId, boolean notifyEmail) {
        AppUser user = find(userId);
        user.setNotifyEmail(notifyEmail);
        return me(users.save(user), userId);
    }

    public PreferencesResponse preferences(long userId) {
        return PreferencesResponse.of(find(userId));
    }

    /** Só muda o que veio no corpo; campo ausente (null) fica como está. */
    @Transactional
    public PreferencesResponse updatePreferences(long userId, PreferencesRequest request) {
        AppUser user = find(userId);
        if (request.notifyEmail() != null) user.setNotifyEmail(request.notifyEmail());
        if (request.recapEmail() != null) user.setRecapEmail(request.recapEmail());
        if (request.weeklyEmail() != null) user.setWeeklyEmail(request.weeklyEmail());
        return PreferencesResponse.of(users.save(user));
    }

    private ApplicationEventPublisher events = event -> {};

    @Autowired
    void setEvents(ApplicationEventPublisher events) {
        this.events = events;
    }

    /** O banco apaga reuniões e dados ligados em cascata (ON DELETE CASCADE). */
    @Transactional
    public void delete(long userId) {
        AppUser user = find(userId);
        billing.cancelAllOf(userId); // antes de apagar: se falhar, nada é apagado (#518)
        audio.deleteAllOf(userId);
        users.delete(user);
        events.publishEvent(new TranscriptsForgotten(null));
        sessions.forget(userId); // conta apagada: os tokens dela deixam de valer na hora (#174)
    }

    /** Sair de todos os dispositivos (#174): todo token emitido antes deixa de valer. */
    public void logoutAll(long userId) {
        find(userId);
        sessions.bump(userId);
    }

    private AppUser find(long userId) {
        return users.findById(userId).orElseThrow(() -> new UnauthorizedException("Sessão inválida. Entre de novo."));
    }
}
