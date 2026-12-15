package app.ouvira.api.config;

import app.ouvira.api.provider.BillingProvider;
import app.ouvira.api.provider.FakeBillingProvider;
import app.ouvira.api.provider.StripeBillingProvider;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Escolhe o gateway: Stripe quando há {@code STRIPE_SECRET_KEY}; senão o de demonstração (dev), que ativa o plano
 * sem cobrar. Os segredos vêm só do ambiente. O de demonstração só deixa assinar com
 * {@code BILLING_DEMO_CHECKOUT=true} (dev e demo); sem isso, o checkout fica fechado (beta em produção).
 */
@Configuration
public class BillingConfig {

    @Bean
    @ConditionalOnExpression("!'${ouvira.billing.stripe.secret-key:}'.isEmpty()")
    BillingProvider stripeBillingProvider(
            @Value("${ouvira.billing.stripe.secret-key}") String secretKey,
            @Value("${ouvira.billing.stripe.webhook-secret:}") String webhookSecret,
            @Value("${ouvira.billing.stripe.prices.pro-mensal:}") String proMensal,
            @Value("${ouvira.billing.stripe.prices.pro-anual:}") String proAnual,
            @Value("${ouvira.billing.stripe.prices.equipe-mensal:}") String equipeMensal,
            @Value("${ouvira.billing.stripe.prices.equipe-anual:}") String equipeAnual,
            @Value("${ouvira.billing.stripe.prices.empresa-mensal:}") String empresaMensal,
            @Value("${ouvira.billing.stripe.prices.empresa-anual:}") String empresaAnual) {
        Map<String, String> prices = new LinkedHashMap<>();
        prices.put("PRO:mensal", proMensal);
        prices.put("PRO:anual", proAnual);
        prices.put("EQUIPE:mensal", equipeMensal);
        prices.put("EQUIPE:anual", equipeAnual);
        prices.put("EMPRESA:mensal", empresaMensal);
        prices.put("EMPRESA:anual", empresaAnual);
        prices.values().removeIf(String::isBlank);
        return new StripeBillingProvider(secretKey, webhookSecret, prices);
    }

    @Bean
    @ConditionalOnExpression("'${ouvira.billing.stripe.secret-key:}'.isEmpty()")
    BillingProvider fakeBillingProvider(Clock clock,
                                        @Value("${ouvira.billing.demo-checkout:false}") boolean demoCheckout) {
        return new FakeBillingProvider(clock, demoCheckout);
    }
}
