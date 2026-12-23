package app.ouvira.api.service;

import java.util.ArrayList;
import app.ouvira.api.dto.CheckoutRequest;
import app.ouvira.api.dto.UrlResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.BillingInterval;
import app.ouvira.api.model.Plan;
import app.ouvira.api.model.Subscription;
import app.ouvira.api.provider.BillingProvider;
import app.ouvira.api.provider.BillingProvider.BillingEvent;
import app.ouvira.api.provider.BillingProvider.CheckoutCommand;
import app.ouvira.api.provider.BillingProvider.CheckoutResult;
import app.ouvira.api.provider.BillingProvider.EventType;
import app.ouvira.api.provider.BillingProvider.Owner;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.BillingEventRepository;
import app.ouvira.api.repository.SubscriptionRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Compra, portal e webhooks. Só aqui a assinatura muda: o checkout só abre o pagamento; quem ativa o plano é o
 * evento do gateway (no modo demonstração, o evento vem pronto na resposta do checkout).
 */
@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final BillingProvider provider;
    private final SubscriptionRepository subscriptions;
    private final BillingEventRepository events;
    private final PlanService plans;
    private final AudioService audio;
    private final AppUserRepository users;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final String appUrl;

    public BillingService(BillingProvider provider, SubscriptionRepository subscriptions, BillingEventRepository events,
                          PlanService plans, AudioService audio, AppUserRepository users, Clock clock,
                          PlatformTransactionManager txManager,
                          @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.provider = provider;
        this.subscriptions = subscriptions;
        this.events = events;
        this.plans = plans;
        this.audio = audio;
        this.users = users;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    private String plansPage(String query) {
        return appUrl + "/app/planos/" + query;
    }

    // ---- checkout e portal ----

    /** Mensagem do checkout fechado (beta sem Stripe). */
    public static final String CHECKOUT_CLOSED = "Os planos pagos abrem depois do beta. Por enquanto, todo mundo usa o plano Grátis, sem cartão.";

    public boolean checkoutOpen() {
        return provider.checkoutOpen();
    }

    public UrlResponse checkout(long userId, CheckoutRequest request) {
        return checkout(userId, request, null);
    }

    /** {@code teamId}: chave interna da equipe, já traduzida do id público pelo controller. */
    public UrlResponse checkout(long userId, CheckoutRequest request, Long teamId) {
        if (!provider.checkoutOpen()) throw new ConflictException(CHECKOUT_CLOSED);
        Plan plan = Plan.parse(request.plan());
        BillingInterval interval = BillingInterval.parse(request.interval());
        if (plan == null || !plan.isPaid()) throw new BadRequestException("Escolha um plano pago.");
        if (interval == null) throw new BadRequestException("Escolha o pagamento mensal ou anual.");
        AppUser user = users.findById(userId).orElseThrow(() -> new UnauthorizedException("Sessão inválida. Entre de novo."));

        Owner owner;
        int seats;
        if (plan.isTeamPlan()) {
            if (teamId == null) {
                throw new BadRequestException("Escolha a equipe que vai usar o plano " + plan.displayName() + ".");
            }
            plans.ownedTeam(userId, teamId)
                    .orElseThrow(() -> new NotFoundException("Equipe não encontrada ou você não é a dona dela."));
            seats = request.seats() == null ? plan.minSeats() : request.seats();
            if (seats < plan.minSeats()) {
                throw new BadRequestException("O plano " + plan.displayName() + " exige no mínimo " + plan.minSeats() + " licenças.");
            }
            if (seats > 1000) throw new BadRequestException("Quantidade de licenças inválida.");
            owner = new Owner(Subscription.TEAM, teamId);
        } else {
            seats = 1;
            owner = new Owner(Subscription.USER, userId);
        }
        Optional<Subscription> current = subscriptions.findCurrent(owner.type(), owner.id());
        if (current.filter(Subscription::grantsPlan).isPresent()) {
            throw new ConflictException("Já existe uma assinatura ativa. Use \"Gerenciar assinatura\" para trocar de plano ou cancelar.");
        }
        String customer = current.map(Subscription::getStripeCustomerId).orElse(null);
        CheckoutResult result = provider.createCheckout(new CheckoutCommand(owner, plan, interval, seats,
                user.getEmail(), customer, plansPage("?assinatura=ok"), plansPage("?assinatura=cancelada")));
        result.immediateEvent().ifPresent(this::process);
        return new UrlResponse(result.url());
    }

    public UrlResponse portal(long userId) {
        Subscription sub = manageable(userId)
                .orElseThrow(() -> new BadRequestException("Você ainda não tem uma assinatura para gerenciar."));
        if (sub.getStripeCustomerId() == null) {
            throw new BadRequestException("Você ainda não tem uma assinatura para gerenciar.");
        }
        return new UrlResponse(provider.portalUrl(sub.getStripeCustomerId(), plansPage("")));
    }

    /** A assinatura que a pessoa administra: a que vale para ela (se for dona) ou qualquer uma que ela tenha. */
    private Optional<Subscription> manageable(long userId) {
        Optional<Subscription> personal = subscriptions.findCurrent(Subscription.USER, userId);
        List<Subscription> teams = subscriptions.findCurrentOwnedTeamPlans(userId);
        Subscription effective = plans.effective(userId).subscription();
        if (effective != null && (!effective.isTeam() || teams.contains(effective))) return Optional.of(effective);
        if (personal.isPresent()) return personal;
        return teams.stream().findFirst();
    }

    /**
     * Cancela no gateway as assinaturas da pessoa e das equipes dela, antes da exclusão da conta (#518).
     * Qualquer falha interrompe a exclusão; tentar de novo é seguro porque o cancelamento é idempotente.
     */
    public void cancelAllOf(long userId) {
        List<Subscription> current = new ArrayList<>(subscriptions.findCurrentOwnedTeamPlans(userId));
        subscriptions.findCurrent(Subscription.USER, userId).ifPresent(current::add);
        for (Subscription sub : current) {
            if (sub.getStripeSubscriptionId() != null) {
                if (provider.name().equals(sub.getProvider())) {
                    provider.cancelSubscription(sub.getStripeSubscriptionId());
                } else if ("stripe".equals(sub.getProvider())) {
                    // Cobrança real sem a Stripe configurada: não dá para fingir que cancelou.
                    log.error("Assinatura {} da Stripe sem a Stripe configurada; exclusão recusada", sub.getId());
                    throw new ConflictException(BillingProvider.CANCEL_FAILED);
                }
            }
            sub.setStatus(Subscription.CANCELADA);
            sub.setCancelAtPeriodEnd(false);
            sub.touch(OffsetDateTime.now(clock));
            subscriptions.save(sub);
        }
    }

    // ---- webhook ----

    /** Confere a assinatura do evento e aplica. Evento repetido é ignorado. */
    public void handleWebhook(String payload, String signatureHeader) {
        process(provider.parseWebhook(payload, signatureHeader));
    }

    /** Aplica um evento já traduzido, uma vez só por id. Público para os testes com eventos falsos. */
    public void process(BillingEvent event) {
        if (event.type() == EventType.IGNORED) return;
        Set<Long> affected = tx.execute(status -> {
            if (!events.register(provider.name(), event.id(), event.type().name())) {
                log.info("Evento {} já tratado; ignorado", event.id());
                return Set.<Long>of();
            }
            return apply(event);
        });
        if (affected == null) return;
        for (Long userId : affected) {
            try {
                audio.applyPlanRetention(userId);
            } catch (RuntimeException e) {
                log.error("Falha ao ajustar o prazo do áudio de {}", userId, e);
            }
        }
    }

    private Set<Long> apply(BillingEvent e) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Subscription sub = locate(e).orElse(null);
        switch (e.type()) {
            case CHECKOUT_COMPLETED -> {
                if (e.owner() == null || e.plan() == null || e.interval() == null) {
                    log.warn("checkout concluído sem dono, plano ou ciclo (evento {}); ignorado", e.id());
                    return Set.of();
                }
                if (sub == null) {
                    sub = new Subscription(e.owner().type(), e.owner().id(), e.plan(), e.interval(),
                            e.status() == null ? Subscription.ATIVA : e.status(),
                            e.seats() == null ? Math.max(1, e.plan().minSeats()) : e.seats(), provider.name());
                }
                fill(sub, e);
            }
            case SUBSCRIPTION_UPDATED -> {
                if (sub == null) {
                    if (e.owner() == null || e.plan() == null || e.interval() == null
                            || Subscription.CANCELADA.equals(e.status())) return Set.of();
                    sub = new Subscription(e.owner().type(), e.owner().id(), e.plan(), e.interval(),
                            Subscription.INCOMPLETA, e.seats() == null ? 1 : e.seats(), provider.name());
                }
                fill(sub, e);
            }
            case SUBSCRIPTION_DELETED -> {
                if (sub == null) return Set.of();
                sub.setStatus(Subscription.CANCELADA);
                sub.setCancelAtPeriodEnd(false);
                if (e.subscriptionId() != null) sub.setStripeSubscriptionId(e.subscriptionId());
            }
            case PAYMENT_FAILED -> {
                if (sub == null) return Set.of();
                if (Subscription.ATIVA.equals(sub.getStatus())) sub.setStatus(Subscription.EM_ATRASO);
            }
            default -> {
                return Set.of();
            }
        }
        sub.touch(now);
        sub = subscriptions.save(sub);
        Set<Long> affected = new HashSet<>();
        if (sub.isTeam()) affected.addAll(plans.syncSeats(sub));
        else affected.add(sub.getOwnerId());
        return affected;
    }

    private Optional<Subscription> locate(BillingEvent e) {
        if (e.subscriptionId() != null) {
            Optional<Subscription> byId = subscriptions.findByStripeSubscriptionId(e.subscriptionId());
            if (byId.isPresent()) return byId;
        }
        if (e.owner() != null) return subscriptions.findCurrent(e.owner().type(), e.owner().id());
        return Optional.empty();
    }

    /** Copia só o que o evento trouxe. */
    private void fill(Subscription sub, BillingEvent e) {
        if (e.plan() != null) sub.setPlan(e.plan());
        if (e.interval() != null) sub.setInterval(e.interval());
        if (e.seats() != null && e.seats() > 0) sub.setSeats(e.seats());
        if (e.status() != null) sub.setStatus(e.status());
        if (e.customerId() != null) sub.setStripeCustomerId(e.customerId());
        if (e.subscriptionId() != null) sub.setStripeSubscriptionId(e.subscriptionId());
        if (e.periodEnd() != null) sub.setCurrentPeriodEnd(e.periodEnd());
        if (e.cancelAtPeriodEnd() != null) sub.setCancelAtPeriodEnd(e.cancelAtPeriodEnd());
        sub.setProvider(provider.name());
    }
}
