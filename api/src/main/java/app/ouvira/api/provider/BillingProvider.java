package app.ouvira.api.provider;

import app.ouvira.api.model.BillingInterval;
import app.ouvira.api.model.Plan;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Gateway de cobrança (Stripe em produção; {@code FakeBillingProvider} em dev e demo). O resto da API só
 * enxerga estes tipos: nenhum objeto do Stripe passa daqui.
 */
public interface BillingProvider {

    String CANCEL_FAILED = "Não consegui cancelar sua assinatura agora, então sua conta não foi excluída. "
            + "Tente de novo em instantes ou fale com o suporte.";

    /** Nome gravado em {@code subscription.provider} e em {@code billing_event.provider}. */
    String name();

    /** Abre o checkout de uma assinatura. O fake já devolve o evento de ativação para a API aplicar. */
    CheckoutResult createCheckout(CheckoutCommand command);

    /** Portal do cliente (trocar cartão, cancelar, baixar faturas). */
    String portalUrl(String customerId, String returnUrl);

    /** Confere a assinatura do webhook e traduz o evento. Assinatura inválida: {@code InvalidWebhookException}. */
    BillingEvent parseWebhook(String payload, String signatureHeader);

    /**
     * Cancela a assinatura na hora (sem esperar o fim do ciclo). Idempotente: assinatura que já está cancelada
     * ou que o gateway não conhece não é erro. Falhou o cancelamento: {@code ConflictException} em PT-BR.
     */
    void cancelSubscription(String subscriptionId);

    /** Dono da assinatura: pessoa ou equipe. */
    record Owner(String type, long id) {
        public String reference() {
            return type + ":" + id;
        }

        public static Owner parse(String reference) {
            if (reference == null) return null;
            int i = reference.indexOf(':');
            if (i < 1) return null;
            try {
                return new Owner(reference.substring(0, i), Long.parseLong(reference.substring(i + 1)));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    record CheckoutCommand(Owner owner, Plan plan, BillingInterval interval, int seats, String customerEmail,
                           String existingCustomerId, String successUrl, String cancelUrl) {}

    record CheckoutResult(String url, Optional<BillingEvent> immediateEvent) {
        public static CheckoutResult redirect(String url) {
            return new CheckoutResult(url, Optional.empty());
        }
    }

    enum EventType { CHECKOUT_COMPLETED, SUBSCRIPTION_UPDATED, SUBSCRIPTION_DELETED, PAYMENT_FAILED, IGNORED }

    /**
     * Evento já traduzido. {@code status} usa os valores do banco (ativa, em_atraso, cancelada, incompleta).
     * Campos que o evento não traz ficam {@code null}.
     */
    record BillingEvent(String id, EventType type, Owner owner, Plan plan, BillingInterval interval, Integer seats,
                        String customerId, String subscriptionId, String status, OffsetDateTime periodEnd,
                        Boolean cancelAtPeriodEnd) {}

    /** Se dá para assinar agora. Só o gateway de demonstração pode vir fechado (beta sem Stripe). */
    default boolean checkoutOpen() {
        return true;
    }
}
