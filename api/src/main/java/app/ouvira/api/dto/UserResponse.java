package app.ouvira.api.dto;

import app.ouvira.api.model.AppUser;

public record UserResponse(long id, String name, String email, String avatarUrl) {
    public static UserResponse of(AppUser u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getAvatarUrl());
    }
}
