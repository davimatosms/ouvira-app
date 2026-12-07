package app.ouvira.api.config;

import app.ouvira.api.controller.McpController;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.service.McpTokenService;
import app.ouvira.api.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: origens em {@code ouvira.cors-origins} (CORS_ORIGINS, separadas por vírgula).
 * Aceita padrões com {@code *}, como {@code https://*.ouvira.pages.dev} (previews do Cloudflare Pages).
 * A extensão do Chrome precisa entrar na lista como {@code chrome-extension://<id>}.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] corsOrigins;
    private final int waitlistLimit;
    private final int publicShareLimit;
    private final int feedbackLimit;
    private final int askLimit;
    private final int mcpLimit;
    private final int mcpIpLimit;

    public WebConfig(@Value("${ouvira.cors-origins}") String[] corsOrigins,
                     @Value("${ouvira.waitlist.rate-limit-per-minute:5}") int waitlistLimit,
                     @Value("${ouvira.share.rate-limit-per-minute:30}") int publicShareLimit,
                     @Value("${ouvira.feedback.rate-limit-per-minute:10}") int feedbackLimit,
                     @Value("${ouvira.ask.rate-limit-per-minute:6}") int askLimit,
                     @Value("${ouvira.mcp.rate-limit-per-minute:60}") int mcpLimit,
                     @Value("${ouvira.mcp.ip-rate-limit-per-minute:300}") int mcpIpLimit) {
        this.corsOrigins = corsOrigins;
        this.waitlistLimit = waitlistLimit;
        this.publicShareLimit = publicShareLimit;
        this.feedbackLimit = feedbackLimit;
        this.askLimit = askLimit;
        this.mcpLimit = mcpLimit;
        this.mcpIpLimit = mcpIpLimit;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(corsOrigins)
                .allowedMethods("GET", "POST", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", RequestIdFilter.HEADER)
                .exposedHeaders(RequestIdFilter.HEADER)
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(waitlistLimit, Clock.systemUTC()))
                .addPathPatterns("/api/waitlist");
        registry.addInterceptor(new RateLimitInterceptor(publicShareLimit, Clock.systemUTC(), ShareLinkException::rateLimited))
                .addPathPatterns("/api/public/share/**");
        // por usuário (o interceptor roda depois da segurança, então o principal já existe)
        registry.addInterceptor(new RateLimitInterceptor(feedbackLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/feedback");
        // Perguntar gasta a cota da Groq, que é de todos: limite por usuário
        registry.addInterceptor(new RateLimitInterceptor(askLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/ask");
        // MCP: limite por token (o cliente de IA pode chamar em rajada) e, mais folgado, por IP contra chute de token
        registry.addInterceptor(new RateLimitInterceptor(mcpLimit, Clock.systemUTC(), WebConfig::tokenKey, TooManyRequestsException::new))
                .addPathPatterns("/mcp");
        registry.addInterceptor(new RateLimitInterceptor(mcpIpLimit, Clock.systemUTC(), r -> "ip:" + r.getRemoteAddr(), TooManyRequestsException::new))
                .addPathPatterns("/mcp");
    }

    /** Chave do limite do MCP: o hash do token enviado (nunca o token em si). */
    private static String tokenKey(HttpServletRequest request) {
        String token = McpController.bearer(request.getHeader("Authorization"));
        return token == null ? "ip:" + request.getRemoteAddr() : "t:" + McpTokenService.hash(token);
    }

    private static String userOrIp(HttpServletRequest request) {
        var p = request.getUserPrincipal();
        return p != null ? "u:" + p.getName() : "ip:" + request.getRemoteAddr();
    }
}
