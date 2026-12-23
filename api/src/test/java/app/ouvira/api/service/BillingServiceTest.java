package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.CheckoutRequest;
import app.ouvira.api.dto.UrlResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.BillingInterval;
import app.ouvira.api.model.Plan;
import app.ouvira.api.model.Subscription;
import app.ouvira.api.model.Team;
import app.ouvira.api.provider.BillingProvider;
import app.ouvira.api.provider.BillingProvider.BillingEvent;
import app.ouvira.api.provider.BillingProvider.EventType;
import app.ouvira.api.provider.BillingProvider.Owner;
import app.ouvira.api.provider.FakeBillingProvider;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.BillingEventRepository;
import app.ouvira.api.repository.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;

/** Checkout, portal e webhook com eventos falsos (nada do Stripe aqui; o Stripe tem teste próprio). */
class BillingServiceTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);

    BillingProvider provider = mock(BillingProvider.class);
    SubscriptionRepository subs = mock(SubscriptionRepository.class);
    BillingEventRepository events = mock(BillingEventRepository.class);
    PlanService plans = mock(PlanService.class);
    AudioService audio = mock(AudioService.class);
    AppUserRepository users = mock(AppUserRepository.class);
    BillingService service;

    @BeforeEach
    void setUp() {
        service = new BillingService(provider, subs, events, plans, audio, users, CLOCK,
                mock(PlatformTransactionManager.class), "http://app/");
        when(provider.name()).thenReturn("stripe");
        when(provider.checkoutOpen()).thenReturn(true);
        when(events.register(any(), any(), any())).thenReturn(true);
        when(subs.save(any(Subscription.class))).thenAnswer(i -> i.getArgument(0));
        when(subs.findCurrent(any(), any())).thenReturn(Optional.empty());
        when(subs.findByStripeSubscriptionId(any())).thenReturn(Optional.empty());
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("ana@exemplo.com")));
        when(plans.syncSeats(any())).thenReturn(Set.of(1L, 2L));
    }

    private static BillingEvent checkout(String id, Owner owner, Plan plan, int seats) {
        return new BillingEvent(id, EventType.CHECKOUT_COMPLETED, owner, plan, BillingInterval.ANUAL, seats, "cus_1",
                "sub_1", Subscription.ATIVA, null, null);
    }

    // ---- webhook ----

    @Test
    void checkoutConcluidoCriaAssinaturaAtivaEAjustaOAudio() {
        service.process(checkout("evt_1", new Owner("USER", 1), Plan.PRO, 1));

        ArgumentCaptor<Subscription> saved = ArgumentCaptor.forClass(Subscription.class);
        verify(subs).save(saved.capture());
        Subscription s = saved.getValue();
        assertEquals(Plan.PRO, s.getPlan());
        assertEquals(Subscription.ATIVA, s.getStatus());
        assertEquals(BillingInterval.ANUAL, s.getInterval());
        assertEquals("cus_1", s.getStripeCustomerId());
        assertEquals("sub_1", s.getStripeSubscriptionId());
        assertEquals(1, s.getSeats());
        verify(audio).applyPlanRetention(1L);
        verify(plans, never()).syncSeats(any());
    }

    @Test
    void checkoutDeEquipeDistribuiLicencasEAjustaOAudioDeQuemMudou() {
        service.process(checkout("evt_2", new Owner("TEAM", 50), Plan.EQUIPE, 5));

        verify(plans).syncSeats(any(Subscription.class));
        verify(audio).applyPlanRetention(1L);
        verify(audio).applyPlanRetention(2L);
    }

    @Test
    void eventoRepetidoEIgnorado() {
        when(events.register("stripe", "evt_1", "CHECKOUT_COMPLETED")).thenReturn(false);
        service.process(checkout("evt_1", new Owner("USER", 1), Plan.PRO, 1));
        verify(subs, never()).save(any());
        verifyNoInteractions(audio);
    }

    @Test
    void eventoDeTipoIgnoradoNaoFazNada() {
        service.process(new BillingEvent("evt_x", EventType.IGNORED, null, null, null, null, null, null, null, null, null));
        verifyNoInteractions(events, subs, audio);
    }

    @Test
    void atualizacaoMudaLicencasStatusEFimDoPeriodo() {
        Subscription existing = new Subscription("TEAM", 50L, Plan.EQUIPE, BillingInterval.MENSAL, Subscription.ATIVA, 3, "stripe");
        when(subs.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.of(existing));
        OffsetDateTime end = OffsetDateTime.parse("2027-01-07T12:00:00Z");

        service.process(new BillingEvent("evt_3", EventType.SUBSCRIPTION_UPDATED, new Owner("TEAM", 50), Plan.EQUIPE,
                BillingInterval.MENSAL, 6, "cus_1", "sub_1", Subscription.ATIVA, end, true));

        assertEquals(6, existing.getSeats());
        assertEquals(end, existing.getCurrentPeriodEnd());
        assertTrue(existing.isCancelAtPeriodEnd());
    }

    @Test
    void atualizacaoSemAssinaturaConhecidaESemDonoEIgnorada() {
        service.process(new BillingEvent("evt_4", EventType.SUBSCRIPTION_UPDATED, null, null, null, 2, "cus", "sub_z",
                Subscription.ATIVA, null, null));
        verify(subs, never()).save(any());
    }

    @Test
    void assinaturaApagadaCancelaERebaixaOAudio() {
        Subscription existing = new Subscription("USER", 1L, Plan.PRO, BillingInterval.MENSAL, Subscription.ATIVA, 1, "stripe");
        when(subs.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.of(existing));

        service.process(new BillingEvent("evt_5", EventType.SUBSCRIPTION_DELETED, null, null, null, null, "cus_1",
                "sub_1", Subscription.CANCELADA, null, null));

        assertEquals(Subscription.CANCELADA, existing.getStatus());
        verify(audio).applyPlanRetention(1L);
    }

    @Test
    void pagamentoQueFalhouColocaEmAtrasoMasMantemOPlano() {
        Subscription existing = new Subscription("USER", 1L, Plan.PRO, BillingInterval.MENSAL, Subscription.ATIVA, 1, "stripe");
        when(subs.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.of(existing));

        service.process(new BillingEvent("evt_6", EventType.PAYMENT_FAILED, null, null, null, null, "cus_1", "sub_1",
                Subscription.EM_ATRASO, null, null));

        assertEquals(Subscription.EM_ATRASO, existing.getStatus());
        assertTrue(existing.grantsPlan());
    }

    @Test
    void webhookPassaPeloProviderQueVerificaAAssinatura() {
        when(provider.parseWebhook("{}", "t=1,v1=abc")).thenReturn(checkout("evt_7", new Owner("USER", 1), Plan.PRO, 1));
        service.handleWebhook("{}", "t=1,v1=abc");
        verify(provider).parseWebhook("{}", "t=1,v1=abc");
        verify(subs).save(any(Subscription.class));
    }

    // ---- checkout ----

    @Test
    void checkoutDoProAbreOPagamentoComEmailEUrlsDoApp() {
        when(provider.createCheckout(any())).thenReturn(BillingProvider.CheckoutResult.redirect("https://pay/1"));

        UrlResponse r = service.checkout(1L, new CheckoutRequest("PRO", "anual", null, null));

        assertEquals("https://pay/1", r.url());
        ArgumentCaptor<BillingProvider.CheckoutCommand> cmd = ArgumentCaptor.forClass(BillingProvider.CheckoutCommand.class);
        verify(provider).createCheckout(cmd.capture());
        assertEquals(new Owner("USER", 1), cmd.getValue().owner());
        assertEquals(1, cmd.getValue().seats());
        assertEquals("ana@exemplo.com", cmd.getValue().customerEmail());
        assertEquals("http://app/app/planos/?assinatura=ok", cmd.getValue().successUrl());
        // a assinatura só nasce quando o webhook chega
        verify(subs, never()).save(any());
    }

    @Test
    void checkoutNoModoDemoAtivaNaHora() {
        BillingService demo = new BillingService(new FakeBillingProvider(CLOCK), subs, events, plans, audio, users, CLOCK,
                mock(PlatformTransactionManager.class), "http://app");
        UrlResponse r = demo.checkout(1L, new CheckoutRequest("PRO", "mensal", null, null));

        assertEquals("http://app/app/planos/?assinatura=ok", r.url());
        ArgumentCaptor<Subscription> saved = ArgumentCaptor.forClass(Subscription.class);
        verify(subs).save(saved.capture());
        assertEquals("demo", saved.getValue().getProvider());
        assertEquals(Plan.PRO, saved.getValue().getPlan());
        assertEquals(Subscription.ATIVA, saved.getValue().getStatus());
    }

    @Test
    void checkoutFechadoNoBetaSemStripeNaoAtivaPlano() {
        BillingService beta = new BillingService(new FakeBillingProvider(CLOCK, false), subs, events, plans, audio, users, CLOCK,
                mock(PlatformTransactionManager.class), "http://app");

        assertFalse(beta.checkoutOpen());
        ConflictException e = assertThrows(ConflictException.class,
                () -> beta.checkout(1L, new CheckoutRequest("PRO", "mensal", null, null)));
        assertEquals(BillingService.CHECKOUT_CLOSED, e.getMessage());
        verify(subs, never()).save(any());
        assertTrue(service.checkoutOpen());
    }

    @Test
    void checkoutRejeitaPlanoOuCicloInvalidos() {
        assertThrows(BadRequestException.class, () -> service.checkout(1L, new CheckoutRequest("FREE", "mensal", null, null)));
        assertThrows(BadRequestException.class, () -> service.checkout(1L, new CheckoutRequest("XYZ", "mensal", null, null)));
        assertThrows(BadRequestException.class, () -> service.checkout(1L, new CheckoutRequest("PRO", "semanal", null, null)));
    }

    @Test
    void planoDeEquipeExigeEquipeMinimoDeLicencasEDonaDaEquipe() {
        assertThrows(BadRequestException.class, () -> service.checkout(1L, new CheckoutRequest("EQUIPE", "mensal", 3, null)));

        when(plans.ownedTeam(1L, 50L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.checkout(1L, new CheckoutRequest("EQUIPE", "mensal", 3, "x"), 50L));

        when(plans.ownedTeam(1L, 50L)).thenReturn(Optional.of(new Team("Produto", 1L)));
        assertThrows(BadRequestException.class, () -> service.checkout(1L, new CheckoutRequest("EQUIPE", "mensal", 2, "x"), 50L));
        assertThrows(BadRequestException.class, () -> service.checkout(1L, new CheckoutRequest("EMPRESA", "mensal", 9, "x"), 50L));
    }

    @Test
    void planoDeEquipeUsaOMinimoQuandoNaoInformaLicencas() {
        when(plans.ownedTeam(1L, 50L)).thenReturn(Optional.of(new Team("Produto", 1L)));
        when(provider.createCheckout(any())).thenReturn(BillingProvider.CheckoutResult.redirect("https://pay/2"));

        service.checkout(1L, new CheckoutRequest("EMPRESA", "anual", null, "x"), 50L);

        ArgumentCaptor<BillingProvider.CheckoutCommand> cmd = ArgumentCaptor.forClass(BillingProvider.CheckoutCommand.class);
        verify(provider).createCheckout(cmd.capture());
        assertEquals(10, cmd.getValue().seats());
        assertEquals(new Owner("TEAM", 50), cmd.getValue().owner());
    }

    @Test
    void jaTendoAssinaturaAtivaMandaParaOPortal() {
        when(subs.findCurrent("USER", 1L)).thenReturn(Optional.of(
                new Subscription("USER", 1L, Plan.PRO, BillingInterval.MENSAL, Subscription.ATIVA, 1, "stripe")));
        assertThrows(ConflictException.class, () -> service.checkout(1L, new CheckoutRequest("PRO", "mensal", null, null)));
    }

    // ---- portal ----

    @Test
    void portalAbreOPortalDoClienteDaAssinaturaPessoal() {
        Subscription s = new Subscription("USER", 1L, Plan.PRO, BillingInterval.MENSAL, Subscription.ATIVA, 1, "stripe");
        s.setStripeCustomerId("cus_9");
        when(subs.findCurrent("USER", 1L)).thenReturn(Optional.of(s));
        when(subs.findCurrentOwnedTeamPlans(1L)).thenReturn(List.of());
        when(plans.effective(1L)).thenReturn(new PlanService.Effective(Plan.PRO, s));
        when(provider.portalUrl("cus_9", "http://app/app/planos/")).thenReturn("https://portal/9");

        assertEquals("https://portal/9", service.portal(1L).url());
    }

    @Test
    void portalSemAssinaturaDaErroEmPortugues() {
        when(subs.findCurrentOwnedTeamPlans(1L)).thenReturn(List.of());
        when(plans.effective(1L)).thenReturn(new PlanService.Effective(Plan.FREE, null));
        BadRequestException e = assertThrows(BadRequestException.class, () -> service.portal(1L));
        assertTrue(e.getMessage().contains("assinatura"));
    }

    // ---- exclusão da conta (#518) ----

    private static Subscription assinatura(String type, long owner, String stripeId, String providerName) {
        Subscription s = new Subscription(type, owner, Plan.PRO, BillingInterval.MENSAL, Subscription.ATIVA, 1, providerName);
        s.setStripeSubscriptionId(stripeId);
        return s;
    }

    @Test
    void excluirContaCancelaAPessoalEADaEquipe() {
        Subscription pessoal = assinatura("USER", 1, "sub_p", "stripe");
        Subscription equipe = assinatura("TEAM", 50, "sub_t", "stripe");
        when(subs.findCurrent("USER", 1L)).thenReturn(Optional.of(pessoal));
        when(subs.findCurrentOwnedTeamPlans(1L)).thenReturn(List.of(equipe));

        service.cancelAllOf(1);

        verify(provider).cancelSubscription("sub_p");
        verify(provider).cancelSubscription("sub_t");
        assertEquals(Subscription.CANCELADA, pessoal.getStatus());
        assertEquals(Subscription.CANCELADA, equipe.getStatus());
    }

    @Test
    void semAssinaturaNaoChamaOGateway() {
        service.cancelAllOf(1);
        verify(provider, never()).cancelSubscription(any());
        verify(subs, never()).save(any());
    }

    @Test
    void falhaNoCancelamentoSobeEAAssinaturaContinua() {
        Subscription pessoal = assinatura("USER", 1, "sub_p", "stripe");
        when(subs.findCurrent("USER", 1L)).thenReturn(Optional.of(pessoal));
        doThrow(new ConflictException(BillingProvider.CANCEL_FAILED)).when(provider).cancelSubscription("sub_p");

        assertThrows(ConflictException.class, () -> service.cancelAllOf(1));
        assertEquals(Subscription.ATIVA, pessoal.getStatus());
    }

    @Test
    void assinaturaDaStripeSemStripeConfiguradaRecusaAExclusao() {
        when(provider.name()).thenReturn("fake");
        when(subs.findCurrent("USER", 1L)).thenReturn(Optional.of(assinatura("USER", 1, "sub_p", "stripe")));

        assertThrows(ConflictException.class, () -> service.cancelAllOf(1));
        verify(provider, never()).cancelSubscription(any());
    }
}
