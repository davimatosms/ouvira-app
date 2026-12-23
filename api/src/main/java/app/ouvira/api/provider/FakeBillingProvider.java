package app.ouvira.api.provider;

import app.ouvira.api.exception.InvalidWebhookException;
import app.ouvira.api.model.Subscription;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Cobrança de mentira, para dev e demo (sem {@code STRIPE_SECRET_KEY}). O "checkout" ativa a assinatura na
 * hora, sem cartão, e devolve para a página de planos. Nunca cobra ninguém e não aceita webhook.
 * Em produção sem Stripe (beta), vem fechado: o checkout recusa e ninguém ganha plano pago de graça.
 */
public class FakeBillingProvider implements BillingProvider {

    private final Clock clock;
    private final boolean checkoutOpen;

    public FakeBillingProvider(Clock clock) {
        this(clock, true);
    }

    public FakeBillingProvider(Clock clock, boolean checkoutOpen) {
        this.clock = clock;
        this.checkoutOpen = checkoutOpen;
    }

    @Override
    public boolean checkoutOpen() {
        return checkoutOpen;
    }

    @Override
    public String name() {
        return "demo";
    }

    @Override
    public CheckoutResult createCheckout(CheckoutCommand c) {
        String id = "fake_" + UUID.randomUUID();
        BillingEvent activated = new BillingEvent(id, EventType.CHECKOUT_COMPLETED, c.owner(), c.plan(), c.interval(),
                c.seats(), "fake_cus_" + c.owner().id(), "fake_sub_" + UUID.randomUUID(), Subscription.ATIVA,
                OffsetDateTime.now(clock).plusMonths(c.interval() == app.ouvira.api.model.BillingInterval.ANUAL ? 12 : 1),
                false);
        return new CheckoutResult(c.successUrl(), Optional.of(activated));
    }

    @Override
    public String portalUrl(String customerId, String returnUrl) {
        return returnUrl;
    }

    @Override
    public void cancelSubscription(String subscriptionId) {
        // Demonstração: não há cobrança de verdade para cancelar.
    }

    @Override
    public BillingEvent parseWebhook(String payload, String signatureHeader) {
        throw new InvalidWebhookException("A cobrança está em modo demonstração e não recebe webhooks.");
    }
}
