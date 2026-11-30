package app.ouvira.api.config.security;

/**
 * Usuário autenticado (principal do Spring Security).
 * Nos controllers: {@code @AuthenticationPrincipal AuthUser user}.
 * O filtro de JWT (etapa 3) monta este objeto a partir do token.
 */
public record AuthUser(long id, String email) {}
