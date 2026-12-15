package app.ouvira.api.config;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.provider.BillingProvider;
import app.ouvira.api.provider.FakeBillingProvider;
import app.ouvira.api.provider.StripeBillingProvider;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** Sem STRIPE_SECRET_KEY entra o gateway de demonstração; com a chave, o Stripe. */
class BillingConfigTest {

    @org.springframework.context.annotation.Configuration
    @Import(BillingConfig.class)
    static class Base {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Base.class);

    @Test
    void semChaveUsaOGatewayDeDemonstracao() {
        runner.run(ctx -> {
            assertEquals(1, ctx.getBeansOfType(BillingProvider.class).size());
            assertInstanceOf(FakeBillingProvider.class, ctx.getBean(BillingProvider.class));
        });
    }

    @Test
    void semStripeOCheckoutFicaFechadoPorPadrao() {
        runner.run(ctx -> assertFalse(ctx.getBean(BillingProvider.class).checkoutOpen()));
        runner.withPropertyValues("ouvira.billing.demo-checkout=true").run(ctx ->
                assertTrue(ctx.getBean(BillingProvider.class).checkoutOpen()));
    }

    @Test
    void chaveEmBrancoTambemEDemonstracao() {
        runner.withPropertyValues("ouvira.billing.stripe.secret-key=").run(ctx ->
                assertInstanceOf(FakeBillingProvider.class, ctx.getBean(BillingProvider.class)));
    }

    @Test
    void comChaveUsaOStripe() {
        runner.withPropertyValues("ouvira.billing.stripe.secret-key=sk_test_x",
                "ouvira.billing.stripe.webhook-secret=whsec_x",
                "ouvira.billing.stripe.prices.pro-mensal=price_1").run(ctx -> {
            assertEquals(1, ctx.getBeansOfType(BillingProvider.class).size());
            assertInstanceOf(StripeBillingProvider.class, ctx.getBean(BillingProvider.class));
        });
    }
}
