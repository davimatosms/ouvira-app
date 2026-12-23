package app.ouvira.api.provider;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.any;
import com.stripe.param.SubscriptionCancelParams;
import com.stripe.net.RequestOptions;
import com.stripe.exception.InvalidRequestException;
import app.ouvira.api.exception.ConflictException;
import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.exception.InvalidWebhookException;
import app.ouvira.api.model.BillingInterval;
import app.ouvira.api.model.Plan;
import app.ouvira.api.model.Subscription;
import app.ouvira.api.provider.BillingProvider.BillingEvent;
import app.ouvira.api.provider.BillingProvider.EventType;
import com.stripe.net.Webhook;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Webhook do Stripe: assinatura verificada de verdade (HMAC) e tradução dos 4 eventos que importam. */
class StripeBillingProviderTest {

    static final String SECRET = "whsec_teste";
    StripeBillingProvider provider = new StripeBillingProvider("sk_test_x", SECRET,
            Map.of("PRO:mensal", "price_pro_m", "EQUIPE:anual", "price_eq_a"));

    private static String event(String id, String type, String object) {
        return """
                {"id":"%s","object":"event","api_version":"2024-12-18.acacia","created":1700000000,
                 "type":"%s","livemode":false,"data":{"object":%s}}""".formatted(id, type, object);
    }

    private static String signed(String payload) throws Exception {
        long t = System.currentTimeMillis() / 1000;
        String sig = Webhook.Util.computeHmacSha256(SECRET, t + "." + payload);
        return "t=" + t + ",v1=" + sig;
    }

    private BillingEvent parse(String payload) throws Exception {
        return provider.parseWebhook(payload, signed(payload));
    }

    @Test
    void rejeitaAssinaturaErradaOuAusente() {
        String payload = event("evt_1", "customer.subscription.deleted", "{\"object\":\"subscription\",\"id\":\"sub_1\"}");
        assertThrows(InvalidWebhookException.class, () -> provider.parseWebhook(payload, "t=1,v1=deadbeef"));
        assertThrows(InvalidWebhookException.class, () -> provider.parseWebhook(payload, null));
        assertThrows(InvalidWebhookException.class, () -> provider.parseWebhook(payload, ""));
    }

    @Test
    void semSegredoDeWebhookRejeitaTudo() {
        StripeBillingProvider semSegredo = new StripeBillingProvider("sk", "", Map.of());
        assertThrows(InvalidWebhookException.class, () -> semSegredo.parseWebhook("{}", "t=1,v1=x"));
    }

    @Test
    void checkoutConcluidoTraduzDonePlanoCicloELicencas() throws Exception {
        BillingEvent e = parse(event("evt_c", "checkout.session.completed", """
                {"object":"checkout.session","id":"cs_1","customer":"cus_1","subscription":"sub_1","payment_status":"paid",
                 "client_reference_id":"TEAM:50",
                 "metadata":{"owner":"TEAM:50","plan":"EQUIPE","interval":"anual","seats":"5"}}"""));
        assertEquals(EventType.CHECKOUT_COMPLETED, e.type());
        assertEquals("evt_c", e.id());
        assertEquals(new BillingProvider.Owner("TEAM", 50), e.owner());
        assertEquals(Plan.EQUIPE, e.plan());
        assertEquals(BillingInterval.ANUAL, e.interval());
        assertEquals(5, e.seats());
        assertEquals("cus_1", e.customerId());
        assertEquals("sub_1", e.subscriptionId());
        assertEquals(Subscription.ATIVA, e.status());
    }

    @Test
    void checkoutNaoPagoFicaIncompleto() throws Exception {
        BillingEvent e = parse(event("evt_c2", "checkout.session.completed", """
                {"object":"checkout.session","id":"cs_2","customer":"cus_1","subscription":"sub_1","payment_status":"unpaid",
                 "metadata":{"owner":"USER:1","plan":"PRO","interval":"mensal","seats":"1"}}"""));
        assertEquals(Subscription.INCOMPLETA, e.status());
    }

    @Test
    void assinaturaAtualizadaTraduzStatusLicencasFimDoPeriodoEPlanoPeloPreco() throws Exception {
        BillingEvent e = parse(event("evt_u", "customer.subscription.updated", """
                {"object":"subscription","id":"sub_1","customer":"cus_1","status":"past_due","cancel_at_period_end":true,
                 "current_period_end":1800000000,
                 "metadata":{"owner":"USER:1","plan":"PRO","interval":"mensal"},
                 "items":{"object":"list","data":[{"object":"subscription_item","id":"si_1","quantity":4,
                   "price":{"object":"price","id":"price_eq_a"}}]}}"""));
        assertEquals(EventType.SUBSCRIPTION_UPDATED, e.type());
        assertEquals(Subscription.EM_ATRASO, e.status());
        assertEquals(4, e.seats());
        assertEquals(Plan.EQUIPE, e.plan());          // o preço manda (troca pelo portal)
        assertEquals(BillingInterval.ANUAL, e.interval());
        assertEquals(1800000000L, e.periodEnd().toEpochSecond());
        assertTrue(e.cancelAtPeriodEnd());
    }

    @Test
    void assinaturaApagadaVemCancelada() throws Exception {
        BillingEvent e = parse(event("evt_d", "customer.subscription.deleted", """
                {"object":"subscription","id":"sub_1","customer":"cus_1","status":"canceled",
                 "metadata":{"owner":"USER:1","plan":"PRO","interval":"mensal"}}"""));
        assertEquals(EventType.SUBSCRIPTION_DELETED, e.type());
        assertEquals(Subscription.CANCELADA, e.status());
        assertEquals("sub_1", e.subscriptionId());
    }

    @Test
    void falhaDePagamentoTrazOClienteEAAssinatura() throws Exception {
        BillingEvent e = parse(event("evt_f", "invoice.payment_failed",
                "{\"object\":\"invoice\",\"id\":\"in_1\",\"customer\":\"cus_1\",\"subscription\":\"sub_1\"}"));
        assertEquals(EventType.PAYMENT_FAILED, e.type());
        assertEquals("sub_1", e.subscriptionId());
        assertEquals(Subscription.EM_ATRASO, e.status());
    }

    @Test
    void outrosEventosViramIgnorados() throws Exception {
        BillingEvent e = parse(event("evt_i", "customer.created", "{\"object\":\"customer\",\"id\":\"cus_1\"}"));
        assertEquals(EventType.IGNORED, e.type());
    }

    @Test
    void mapeiaOsStatusDoStripe() {
        assertEquals(Subscription.ATIVA, StripeBillingProvider.statusOf("active"));
        assertEquals(Subscription.ATIVA, StripeBillingProvider.statusOf("trialing"));
        assertEquals(Subscription.EM_ATRASO, StripeBillingProvider.statusOf("past_due"));
        assertEquals(Subscription.EM_ATRASO, StripeBillingProvider.statusOf("unpaid"));
        assertEquals(Subscription.CANCELADA, StripeBillingProvider.statusOf("canceled"));
        assertEquals(Subscription.INCOMPLETA, StripeBillingProvider.statusOf("incomplete"));
    }

    @Test
    void fakeNaoAceitaWebhook() {
        FakeBillingProvider fake = new FakeBillingProvider(java.time.Clock.systemUTC());
        assertThrows(InvalidWebhookException.class, () -> fake.parseWebhook("{}", "x"));
        assertEquals("demo", fake.name());
    }

    // ---- cancelamento (#518): a Stripe é simulada, nenhuma chamada real ----

    private void cancelar(com.stripe.model.Subscription sub, com.stripe.exception.StripeException falhaAoBuscar) {
        try (var stripe = mockStatic(com.stripe.model.Subscription.class)) {
            var busca = stripe.when(() -> com.stripe.model.Subscription.retrieve(eq("sub_1"), any(RequestOptions.class)));
            if (falhaAoBuscar != null) busca.thenThrow(falhaAoBuscar);
            else busca.thenReturn(sub);
            provider.cancelSubscription("sub_1");
        }
    }

    @Test
    void cancelaAAssinaturaAtiva() throws Exception {
        var sub = mock(com.stripe.model.Subscription.class);
        when(sub.getStatus()).thenReturn("active");
        cancelar(sub, null);
        verify(sub).cancel(any(SubscriptionCancelParams.class), any(RequestOptions.class));
    }

    @Test
    void cancelarOQueJaFoiCanceladoNaoEErro() throws Exception {
        var sub = mock(com.stripe.model.Subscription.class);
        when(sub.getStatus()).thenReturn("canceled");
        cancelar(sub, null);
        verify(sub, never()).cancel(any(SubscriptionCancelParams.class), any(RequestOptions.class));

        cancelar(null, new InvalidRequestException("No such subscription", "id", null, "resource_missing", 404, null));
    }

    @Test
    void falhaDaStripeViraMensagemEmPortugues() {
        var falha = new InvalidRequestException("boom", null, null, "api_error", 500, null);
        var e = assertThrows(ConflictException.class, () -> cancelar(null, falha));
        assertEquals(BillingProvider.CANCEL_FAILED, e.getMessage());
    }
}
