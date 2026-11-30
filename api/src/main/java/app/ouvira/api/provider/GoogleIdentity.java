package app.ouvira.api.provider;

public record GoogleIdentity(String sub, String email, boolean emailVerified, String name, String picture) {}
