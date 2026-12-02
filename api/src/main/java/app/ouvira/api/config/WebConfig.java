package app.ouvira.api.config;

import app.ouvira.api.exception.ShareLinkException;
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

    public WebConfig(@Value("${ouvira.cors-origins}") String[] corsOrigins,
                     @Value("${ouvira.waitlist.rate-limit-per-minute:5}") int waitlistLimit,
                     @Value("${ouvira.share.rate-limit-per-minute:30}") int publicShareLimit) {
        this.corsOrigins = corsOrigins;
        this.waitlistLimit = waitlistLimit;
        this.publicShareLimit = publicShareLimit;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(corsOrigins)
                .allowedMethods("GET", "POST", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type")
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(waitlistLimit, Clock.systemUTC()))
                .addPathPatterns("/api/waitlist");
        registry.addInterceptor(new RateLimitInterceptor(publicShareLimit, Clock.systemUTC(), ShareLinkException::rateLimited))
                .addPathPatterns("/api/public/share/**");
    }
}
