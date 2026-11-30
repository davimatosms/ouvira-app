package app.ouvira.api.service;

import app.ouvira.api.dto.MeResponse;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final AppUserRepository users;
    private final int minutesLimit;

    public UserService(AppUserRepository users,
                       @Value("${ouvira.usage.monthly-minutes-limit:600}") int minutesLimit) {
        this.users = users;
        this.minutesLimit = minutesLimit;
    }

    public MeResponse me(long userId) {
        return MeResponse.of(find(userId), minutesLimit);
    }

    @Transactional
    public MeResponse rename(long userId, String name) {
        AppUser user = find(userId);
        user.setName(name.trim());
        return MeResponse.of(users.save(user), minutesLimit);
    }

    /** O banco apaga reuniões e dados ligados em cascata (ON DELETE CASCADE). */
    @Transactional
    public void delete(long userId) {
        users.delete(find(userId));
    }

    private AppUser find(long userId) {
        return users.findById(userId).orElseThrow(() -> new UnauthorizedException("Sessão inválida. Entre de novo."));
    }
}
