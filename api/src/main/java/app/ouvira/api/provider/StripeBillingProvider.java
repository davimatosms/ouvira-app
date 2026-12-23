package app.ouvira.api.provider;

import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.InvalidWebhookException;
import app.ouvira.api.model.BillingInterval;
import app.ouvira.api.model.Plan;
import app.ouvira.api.model.Subscription;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.model.StripeObject;
import com.stripe.model.SubscriptionItem;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.billingportal.SessionCreateParams;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cobrança pelo Stripe: Checkout em modo assinatura (com quantidade = licenças), portal do cliente e webhook
 * com assinatura verificada. Os ids dos preços vêm da configuração ({@code STRIPE_PRICE_*}), um por
 * plano e ciclo. A assinatura carrega no {@code metadata} quem é o dono, o plano e o ciclo.
 */
public class StripeBillingProvider implements BillingProvider {

    private static final Logger log = LoggerFactory.getLogger(StripeBillingProvider.class);

    private final String secretKey;
    private final String webhookSecret;
    private final Map<String, String> priceIds;   // "PRO:mensal" -> price_...

    public StripeBillingProvider(String secretKey, String webhookSecret, Map<String, String> priceIds) {
        this.secretKey = secretKey;
        this.webhookSecret = webhookSecret;
        this.priceIds = priceIds;
    }

    static String priceKey(Plan plan, BillingInterval interval) {
        return plan.name() + ":" + interval.value();
    }

    private RequestOptions options() {
        return RequestOptions.builder().setApiKey(secretKey).build();
    }

    @Override
    public String name() {
        return "stripe";
    }

    @Override
    public CheckoutResult createCheckout(CheckoutCommand c) {
        String price = priceIds.get(priceKey(c.plan(), c.interval()));
        if (price == null || price.isBlank()) {
            throw new BadRequestException("Este plano ainda não está disponível para assinatura.");
        }
        Map<String, String> metadata = Map.of("owner", c.owner().reference(), "plan", c.plan().name(),
                "interval", c.interval().value(), "seats", String.valueOf(c.seats()));
        com.stripe.param.checkout.SessionCreateParams.Builder params = com.stripe.param.checkout.SessionCreateParams.builder()
                .setMode(com.stripe.param.checkout.SessionCreateParams.Mode.SUBSCRIPTION)
                .setLocale(com.stripe.param.checkout.SessionCreateParams.Locale.PT_BR)
                .setSuccessUrl(c.successUrl())
                .setCancelUrl(c.cancelUrl())
                .setClientReferenceId(c.owner().reference())
                .setAllowPromotionCodes(true)
                .putAllMetadata(metadata)
                .setSubscriptionData(com.stripe.param.checkout.SessionCreateParams.SubscriptionData.builder()
                        .putAllMetadata(metadata).build())
                .addLineItem(com.stripe.param.checkout.SessionCreateParams.LineItem.builder()
                        .setPrice(price).setQuantity((long) c.seats()).build());
        if (c.existingCustomerId() != null) params.setCustomer(c.existingCustomerId());
        else if (c.customerEmail() != null) params.setCustomerEmail(c.customerEmail());
        try {
            return CheckoutResult.redirect(Session.create(params.build(), options()).getUrl());
        } catch (StripeException e) {
            log.error("Stripe: falha ao criar o checkout ({})", e.getCode(), e);
            throw new BadRequestException("Não consegui abrir o pagamento agora. Tente de novo em instantes.");
        }
    }

    @Override
    public String portalUrl(String customerId, String returnUrl) {
        try {
            return com.stripe.model.billingportal.Session.create(
                    SessionCreateParams.builder().setCustomer(customerId).setReturnUrl(returnUrl).build(), options()).getUrl();
        } catch (StripeException e) {
            log.error("Stripe: falha ao abrir o portal ({})", e.getCode(), e);
            throw new BadRequestException("Não consegui abrir o portal de assinatura agora. Tente de novo em instantes.");
        }
    }

    @Override
    public void cancelSubscription(String subscriptionId) {
        try {
            com.stripe.model.Subscription sub = com.stripe.model.Subscription.retrieve(subscriptionId, options());
            if ("canceled".equals(sub.getStatus()) || "incomplete_expired".equals(sub.getStatus())) return;
            sub.cancel(com.stripe.param.SubscriptionCancelParams.builder().build(), options());
        } catch (StripeException e) {
            if ("resource_missing".equals(e.getCode())) return;
            log.error("Stripe: falha ao cancelar a assinatura ({})", e.getCode(), e);
            throw new ConflictException(CANCEL_FAILED);
        }
    }

    @Override
    public BillingEvent parseWebhook(String payload, String signatureHeader) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new InvalidWebhookException("Webhook não configurado.");
        }
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new InvalidWebhookException("Assinatura ausente.");
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            throw new InvalidWebhookException("Assinatura inválida.");
        } catch (RuntimeException e) {
            throw new InvalidWebhookException("Evento ilegível.");
        }
        return translate(event);
    }

    /** Traduz o evento do Stripe; tipos que não interessam viram {@code IGNORED}. Visível para teste. */
    BillingEvent translate(Event event) {
        EventType type = switch (event.getType()) {
            case "checkout.session.completed" -> EventType.CHECKOUT_COMPLETED;
            case "customer.subscription.updated" -> EventType.SUBSCRIPTION_UPDATED;
            case "customer.subscription.deleted" -> EventType.SUBSCRIPTION_DELETED;
            case "invoice.payment_failed" -> EventType.PAYMENT_FAILED;
            default -> EventType.IGNORED;
        };
        if (type == EventType.IGNORED) return ignored(event);
        StripeObject object;
        try {
            object = event.getDataObjectDeserializer().deserializeUnsafe();
        } catch (Exception e) {
            throw new InvalidWebhookException("Evento ilegível.");
        }
        return switch (type) {
            case CHECKOUT_COMPLETED -> fromSession(event.getId(), (Session) object);
            case SUBSCRIPTION_UPDATED, SUBSCRIPTION_DELETED ->
                    fromSubscription(event.getId(), type, (com.stripe.model.Subscription) object);
            case PAYMENT_FAILED -> {
                Invoice invoice = (Invoice) object;
                yield new BillingEvent(event.getId(), type, null, null, null, null, invoice.getCustomer(),
                        invoice.getSubscription(), Subscription.EM_ATRASO, null, null);
            }
            default -> ignored(event);
        };
    }

    private static BillingEvent ignored(Event event) {
        return new BillingEvent(event.getId(), EventType.IGNORED, null, null, null, null, null, null, null, null, null);
    }

    private BillingEvent fromSession(String eventId, Session s) {
        Map<String, String> meta = s.getMetadata() == null ? Map.of() : s.getMetadata();
        Owner owner = Owner.parse(meta.getOrDefault("owner", s.getClientReferenceId()));
        boolean paid = "paid".equals(s.getPaymentStatus()) || "no_payment_required".equals(s.getPaymentStatus());
        return new BillingEvent(eventId, EventType.CHECKOUT_COMPLETED, owner, Plan.parse(meta.get("plan")),
                BillingInterval.parse(meta.get("interval")), parseInt(meta.get("seats")), s.getCustomer(),
                s.getSubscription(), paid ? Subscription.ATIVA : Subscription.INCOMPLETA, null, null);
    }

    private BillingEvent fromSubscription(String eventId, EventType type, com.stripe.model.Subscription sub) {
        Map<String, String> meta = sub.getMetadata() == null ? Map.of() : sub.getMetadata();
        Owner owner = Owner.parse(meta.get("owner"));
        Plan plan = Plan.parse(meta.get("plan"));
        BillingInterval interval = BillingInterval.parse(meta.get("interval"));
        Integer seats = null;
        SubscriptionItem item = sub.getItems() == null || sub.getItems().getData().isEmpty() ? null
                : sub.getItems().getData().get(0);
        if (item != null) {
            if (item.getQuantity() != null) seats = item.getQuantity().intValue();
            // o plano e o ciclo seguem o preço, se a pessoa trocou pelo portal
            String key = item.getPrice() == null ? null : planByPrice(item.getPrice().getId());
            if (key != null) {
                plan = Plan.parse(key.substring(0, key.indexOf(':')));
                interval = BillingInterval.parse(key.substring(key.indexOf(':') + 1));
            }
        }
        OffsetDateTime end = sub.getCurrentPeriodEnd() == null ? null
                : OffsetDateTime.ofInstant(Instant.ofEpochSecond(sub.getCurrentPeriodEnd()), ZoneOffset.UTC);
        return new BillingEvent(eventId, type, owner, plan, interval, seats, sub.getCustomer(), sub.getId(),
                statusOf(sub.getStatus()), end, sub.getCancelAtPeriodEnd());
    }

    private String planByPrice(String priceId) {
        if (priceId == null) return null;
        return priceIds.entrySet().stream().filter(e -> priceId.equals(e.getValue())).map(Map.Entry::getKey)
                .findFirst().orElse(null);
    }

    static String statusOf(String stripeStatus) {
        if (stripeStatus == null) return null;
        return switch (stripeStatus) {
            case "active", "trialing" -> Subscription.ATIVA;
            case "past_due", "unpaid" -> Subscription.EM_ATRASO;
            case "canceled", "incomplete_expired" -> Subscription.CANCELADA;
            case "incomplete" -> Subscription.INCOMPLETA;
            default -> Subscription.EM_ATRASO;
        };
    }

    private static Integer parseInt(String s) {
        try {
            return s == null ? null : Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
