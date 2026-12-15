package app.ouvira.api.dto;

import app.ouvira.api.model.AppUser;

/** {@code onboarded}: já passou pelas boas-vindas; o front abre as boas-vindas enquanto for falso. */
public record UserResponse(long id, String name, String email, String avatarUrl, boolean onboarded) {
    public UserResponse(long id, String name, String email, String avatarUrl) {
        this(id, name, email, avatarUrl, true);
    }

    public static UserResponse of(AppUser u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getAvatarUrl(), u.getOnboardedAt() != null);
    }
}
