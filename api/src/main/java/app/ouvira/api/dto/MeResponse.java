package app.ouvira.api.dto;

import app.ouvira.api.model.AppUser;

/**
 * {@code onboarded}: já passou pelas boas-vindas; o front abre as boas-vindas enquanto for falso.
 * {@code admin}: o e-mail está em {@code ADMIN_EMAILS}; o front mostra o link do painel. Quem decide o acesso
 * continua sendo a API (403 em /api/admin/** para quem não é admin).
 */
public record MeResponse(long id, String name, String email, String avatarUrl, Usage usage, boolean notifyEmail,
                         boolean onboarded, boolean admin) {

    public record Usage(int minutesUsed, int minutesLimit) {}

    public MeResponse(long id, String name, String email, String avatarUrl, Usage usage) {
        this(id, name, email, avatarUrl, usage, true, true, false);
    }

    public MeResponse(long id, String name, String email, String avatarUrl, Usage usage, boolean notifyEmail) {
        this(id, name, email, avatarUrl, usage, notifyEmail, true, false);
    }

    public static MeResponse of(AppUser u, int minutesLimit, boolean admin) {
        return new MeResponse(u.getId(), u.getName(), u.getEmail(), u.getAvatarUrl(),
                new Usage(u.getMonthlySecondsUsed() / 60, minutesLimit), u.isNotifyEmail(), u.getOnboardedAt() != null,
                admin);
    }
}
