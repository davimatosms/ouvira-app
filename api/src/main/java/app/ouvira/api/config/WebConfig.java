package app.ouvira.api.config;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] corsOrigins;
    private final int waitlistLimit;

    public WebConfig(@Value("${ouvira.cors-origins}") String[] corsOrigins,
                     @Value("${ouvira.waitlist.rate-limit-per-minute:5}") int waitlistLimit) {
        this.corsOrigins = corsOrigins;
        this.waitlistLimit = waitlistLimit;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(corsOrigins)
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("Content-Type")
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(waitlistLimit, Clock.systemUTC()))
                .addPathPatterns("/api/waitlist");
    }
}
