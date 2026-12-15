package app.ouvira.api.service;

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

    public UserService(AppUserRepository users, UsageService usage, AudioService audio, PlanService plans) {
        this.users = users;
        this.audio = audio;
        this.usage = usage;
        this.plans = plans;
    }

    public MeResponse me(long userId) {
        usage.resetIfNewMonth(userId);
        return MeResponse.of(find(userId), plans.monthlyMinutes(userId));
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
        return MeResponse.of(users.save(user), plans.monthlyMinutes(userId));
    }

    @Transactional
    public MeResponse setNotifyEmail(long userId, boolean notifyEmail) {
        AppUser user = find(userId);
        user.setNotifyEmail(notifyEmail);
        return MeResponse.of(users.save(user), plans.monthlyMinutes(userId));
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

    /** O banco apaga reuniões e dados ligados em cascata (ON DELETE CASCADE). */
    @Transactional
    public void delete(long userId) {
        AppUser user = find(userId);
        audio.deleteAllOf(userId);
        users.delete(user);
    }

    private AppUser find(long userId) {
        return users.findById(userId).orElseThrow(() -> new UnauthorizedException("Sessão inválida. Entre de novo."));
    }
}
