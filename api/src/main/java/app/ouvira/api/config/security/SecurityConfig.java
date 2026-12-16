package app.ouvira.api.config.security;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * API stateless: rotas públicas (lista de espera, login, health, links compartilhados em /api/public) e o resto exige JWT.
 * O JWT (HS256) vira um principal {@link AuthUser}. {@code /api/admin/**} exige o papel ADMIN,
 * dado a quem tem o e-mail em {@code ouvira.admin.emails} (ver {@link AdminAccess}).
 */
@Configuration
@Import(JwtConfig.class)
public class SecurityConfig {

    @Bean
    AdminAccess adminAccess(@Value("${ouvira.admin.emails:}") String emails,
                            @Value("${ouvira.admin.alert-email:}") String alertEmail) {
        // sem ADMIN_EMAILS, quem recebe os alertas (ADMIN_EMAIL) é o admin
        return new AdminAccess(emails == null || emails.isBlank() ? alertEmail : emails);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AdminAccess admins) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                // nosniff, X-Frame-Options DENY e Cache-Control no-store já vêm do padrão.
                // HSTS fica no Nginx da VPS (#236).
                .headers(h -> h
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .httpStrictTransportSecurity(hsts -> hsts.disable()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        // volta do OAuth (Notion, Slack): vem do navegador sem JWT; o usuário vai no state assinado
                        .requestMatchers(HttpMethod.GET, "/api/integrations/*/callback").permitAll()
                        // catálogo de planos e webhook do gateway (a segurança dele é a assinatura do corpo)
                        .requestMatchers(HttpMethod.GET, "/api/plans").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/billing/webhook").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/calendar/*/callback").permitAll()
                        // serviço bot/: autentica pelo segredo BOT_API_TOKEN (header X-Bot-Token), não por JWT
                        .requestMatchers("/api/internal/bot/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/refresh").authenticated()
                        .requestMatchers("/api/waitlist/**", "/api/waitlist", "/api/auth/**", "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        // servidor MCP: autenticado por token pessoal (ouv_...), checado no McpController
                        .requestMatchers("/mcp").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(j -> j.jwtAuthenticationConverter(authUserConverter(admins))))
                .exceptionHandling(e -> e.accessDeniedHandler(notFoundForDenied()))
                .build();
    }

    /** Corpo igual ao de uma rota que não existe (ApiExceptionHandler, NoResourceFoundException). */
    static final String NOT_FOUND_BODY = "{\"status\":\"erro\",\"message\":\"Rota não encontrada.\"}";

    /**
     * Logado sem permissão (hoje só /api/admin/** para quem não é admin) recebe 404, como uma rota que não existe:
     * um 403 confirmaria que a rota existe (#160). Sem login continua 401.
     */
    static AccessDeniedHandler notFoundForDenied() {
        return (request, response, denied) -> {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(NOT_FOUND_BODY);
        };
    }

    /**
     * Nas rotas públicas (e em /mcp, que usa token próprio, não JWT) o header Authorization é ignorado aqui: quem abre um link compartilhado com uma
     * sessão vencida no navegador não deve receber 401.
     */
    static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        return request -> request.getRequestURI().startsWith("/api/public/") || request.getRequestURI().equals("/mcp")
                ? null : resolver.resolve(request);
    }

    static Converter<Jwt, AbstractAuthenticationToken> authUserConverter(AdminAccess admins) {
        return jwt -> {
            AuthUser user = new AuthUser(Long.parseLong(jwt.getSubject()), jwt.getClaimAsString("email"));
            var roles = admins.isAdmin(user.email()) ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN")) : List.<SimpleGrantedAuthority>of();
            return UsernamePasswordAuthenticationToken.authenticated(user, jwt, roles);
        };
    }
}
