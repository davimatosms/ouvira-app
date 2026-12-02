package app.ouvira.api.config.security;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Quem é admin: e-mails em {@code ouvira.admin.emails} (ADMIN_EMAILS, separados por vírgula).
 * Conferido a cada requisição contra o e-mail do JWT, então tirar alguém da lista corta o acesso na hora.
 * Lista vazia = ninguém é admin.
 */
public class AdminAccess {

    private final Set<String> emails;

    public AdminAccess(String commaSeparated) {
        this.emails = commaSeparated == null ? Set.of() : Arrays.stream(commaSeparated.split(","))
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isAdmin(String email) {
        return email != null && emails.contains(email.trim().toLowerCase(Locale.ROOT));
    }
}
