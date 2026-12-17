package app.ouvira.api.service;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.repository.AppUserRepository;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Quem vê "Pôr o robô no convite" (#472). Até a verificação do Google sair, só os admins (para gravar o vídeo da
 * verificação); depois, todo mundo com {@code ouvira.calendar.bot-invite.all-users}. Sem o e-mail do robô, ninguém.
 */
@Component
public class BotInvitePolicy {

    private final AdminAccess admins;
    private final AppUserRepository users;
    private final String email;
    private final boolean allUsers;

    public BotInvitePolicy(AdminAccess admins, AppUserRepository users,
                           @Value("${ouvira.bot.invite-email:}") String email,
                           @Value("${ouvira.calendar.bot-invite.all-users:false}") boolean allUsers) {
        this.admins = admins;
        this.users = users;
        this.email = email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
        this.allUsers = allUsers;
    }

    /** E-mail do robô em minúsculas; null quando não está configurado. */
    public String email() { return email; }

    public boolean availableFor(long userId) {
        if (email == null) return false;
        if (allUsers) return true;
        return users.findById(userId).map(u -> admins.isAdmin(u.getEmail())).orElse(false);
    }

    public boolean isBot(String attendeeEmail) {
        return email != null && attendeeEmail != null && email.equalsIgnoreCase(attendeeEmail.trim());
    }
}
