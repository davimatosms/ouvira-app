package app.ouvira.api.config;

import app.ouvira.api.provider.UrlGuard;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebhookConfig {

    /** DNS do sistema; os testes trocam por um resolvedor falso. */
    @Bean
    UrlGuard.Resolver urlResolver() {
        return UrlGuard.SYSTEM;
    }
}
