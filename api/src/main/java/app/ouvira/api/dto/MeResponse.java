package app.ouvira.api.dto;

import app.ouvira.api.model.AppUser;

/** {@code onboarded}: já passou pelas boas-vindas; o front abre as boas-vindas enquanto for falso. */
public record MeResponse(long id, String name, String email, String avatarUrl, Usage usage, boolean notifyEmail,
                         boolean onboarded) {

    public record Usage(int minutesUsed, int minutesLimit) {}

    public MeResponse(long id, String name, String email, String avatarUrl, Usage usage) {
        this(id, name, email, avatarUrl, usage, true, true);
    }

    public MeResponse(long id, String name, String email, String avatarUrl, Usage usage, boolean notifyEmail) {
        this(id, name, email, avatarUrl, usage, notifyEmail, true);
    }

    public static MeResponse of(AppUser u, int minutesLimit) {
        return new MeResponse(u.getId(), u.getName(), u.getEmail(), u.getAvatarUrl(),
                new Usage(u.getMonthlySecondsUsed() / 60, minutesLimit), u.isNotifyEmail(), u.getOnboardedAt() != null);
    }
}
