package app.ouvira.api.config.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

/**
 * API stateless: rotas públicas (lista de espera, login, health, links compartilhados em /api/public) e o resto exige JWT.
 * O JWT (HS256) vira um principal {@link AuthUser}.
 */
@Configuration
@Import(JwtConfig.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers("/api/waitlist/**", "/api/waitlist", "/api/auth/**", "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(j -> j.jwtAuthenticationConverter(authUserConverter())))
                .build();
    }

    /**
     * Nas rotas públicas o header Authorization é ignorado: quem abre um link compartilhado com uma
     * sessão vencida no navegador não deve receber 401.
     */
    static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        return request -> request.getRequestURI().startsWith("/api/public/") ? null : resolver.resolve(request);
    }

    static Converter<Jwt, AbstractAuthenticationToken> authUserConverter() {
        return jwt -> {
            AuthUser user = new AuthUser(Long.parseLong(jwt.getSubject()), jwt.getClaimAsString("email"));
            return UsernamePasswordAuthenticationToken.authenticated(user, jwt, java.util.List.of());
        };
    }
}
