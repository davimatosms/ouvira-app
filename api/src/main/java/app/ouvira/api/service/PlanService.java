package app.ouvira.api.service;

import app.ouvira.api.dto.PlanResponse;
import app.ouvira.api.dto.SubscriptionResponse;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Entitlement;
import app.ouvira.api.model.Plan;
import app.ouvira.api.model.Subscription;
import app.ouvira.api.model.Team;
import app.ouvira.api.model.TeamMember;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.SeatAssignmentRepository;
import app.ouvira.api.repository.SubscriptionRepository;
import app.ouvira.api.repository.TeamMemberRepository;
import app.ouvira.api.repository.TeamRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plano de cada pessoa e o que ele permite. Todo recurso pago pergunta aqui ({@link #has}); nenhum outro
 * código olha a assinatura direto. O plano em vigor é o mais forte entre a assinatura pessoal (Pro) e as de
 * equipes em que a pessoa tem licença; sem nenhuma, é o Grátis.
 */
@Service
public class PlanService {

    /** O plano em vigor e a assinatura que o dá ({@code null} no Grátis). */
    public record Effective(Plan plan, Subscription subscription) {}

    static final String AUDIO_LOCKED_MESSAGE = "Ouvir de novo é do plano Pro. Faça o upgrade para ouvir o áudio guardado.";

    private final SubscriptionRepository subscriptions;
    private final SeatAssignmentRepository seats;
    private final TeamMemberRepository members;
    private final TeamRepository teams;
    private final AppUserRepository users;
    private final UsageService usage;
    private final PlanCatalog catalog;

    public PlanService(SubscriptionRepository subscriptions, SeatAssignmentRepository seats,
                       TeamMemberRepository members, TeamRepository teams, AppUserRepository users,
                       UsageService usage, PlanCatalog catalog) {
        this.subscriptions = subscriptions;
        this.seats = seats;
        this.members = members;
        this.teams = teams;
        this.users = users;
        this.usage = usage;
        this.catalog = catalog;
    }

    public static String audioLockedMessage() {
        return AUDIO_LOCKED_MESSAGE;
    }

    // ---- consulta ----

    @Transactional(readOnly = true)
    public Effective effective(long userId) {
        Optional<Subscription> personal = subscriptions.findCurrent(Subscription.USER, userId).filter(Subscription::grantsPlan);
        List<Subscription> candidates = new ArrayList<>(subscriptions.findTeamPlansWithSeat(userId));
        personal.ifPresent(candidates::add);
        return candidates.stream()
                .max(Comparator.comparing((Subscription s) -> s.getPlan()).thenComparing(s -> !s.isTeam()))
                .map(s -> new Effective(s.getPlan(), s))
                .orElse(new Effective(Plan.FREE, null));
    }

    public Plan planOf(long userId) {
        return effective(userId).plan();
    }

    public boolean has(long userId, Entitlement entitlement) {
        return planOf(userId).has(entitlement);
    }

    public Set<Entitlement> entitlements(long userId) {
        Set<Entitlement> set = planOf(userId).entitlements();
        return set.isEmpty() ? EnumSet.noneOf(Entitlement.class) : EnumSet.copyOf(set);
    }

    public int monthlyMinutes(long userId) {
        return catalog.monthlyMinutes(planOf(userId));
    }

    /** Dias de retenção do áudio: 7 no Grátis, 365 nos pagos (configurável). */
    public int audioRetentionDays(long userId) {
        return catalog.audioRetentionDays(planOf(userId));
    }

    public int audioRetentionDays(Plan plan) {
        return catalog.audioRetentionDays(plan);
    }

    // ---- catálogo e resposta da API ----

    public List<PlanResponse> catalog() {
        return java.util.Arrays.stream(Plan.values()).map(p -> new PlanResponse(p.name(), p.displayName(),
                p.monthlyCents(), p.annualCents(), p.minSeats(), catalog.monthlyMinutes(p),
                catalog.audioRetentionDays(p), p.has(Entitlement.AUDIO_REPLAY),
                p.entitlements().stream().map(Enum::name).sorted().toList())).toList();
    }

    /**
     * Não pode ser {@code readOnly}: {@code usage.secondsUsedThisMonth} faz um UPDATE (zera o mês), e o
     * Postgres recusa escrita em transação somente leitura (SQLSTATE 25006), o que dava 500 para todo mundo.
     */
    @Transactional
    public SubscriptionResponse subscription(long userId) {
        Effective eff = effective(userId);
        Plan plan = eff.plan();
        Subscription sub = eff.subscription();
        int minutesUsed = (int) (usage.secondsUsedThisMonth(userId) / 60);
        AppUser user = users.findById(userId).orElse(null);
        String notice = null;
        if (!plan.isPaid() && user != null && user.getAudioShortenedAt() != null) {
            notice = "Seu plano voltou para o Grátis. Os áudios guardados agora ficam por "
                    + catalog.audioRetentionDays(Plan.FREE) + " dias e depois são apagados. Transcrição e resumo continuam.";
        }
        List<String> ent = plan.entitlements().stream().map(Enum::name).sorted().toList();
        if (sub == null) {
            return new SubscriptionResponse(plan.name(), plan.displayName(), null, null, null, null, 1, 1, null, false,
                    false, catalog.monthlyMinutes(plan), minutesUsed, catalog.audioRetentionDays(plan),
                    plan.has(Entitlement.AUDIO_REPLAY), ent, notice, null);
        }
        boolean team = sub.isTeam();
        boolean owner = team ? teams.findById(sub.getOwnerId()).map(t -> t.getOwnerId().equals(userId)).orElse(false)
                : true;
        int used = team ? (int) seats.countByTeamId(sub.getOwnerId()) : 1;
        return new SubscriptionResponse(plan.name(), plan.displayName(), team ? "EQUIPE" : "PESSOAL",
                team ? teams.findById(sub.getOwnerId()).map(app.ouvira.api.model.Team::getPublicId).orElse(null) : null,
                sub.getInterval().value(), sub.getStatus(), sub.getSeats(), used,
                sub.getCurrentPeriodEnd(), sub.isCancelAtPeriodEnd(), owner, catalog.monthlyMinutes(plan),
                minutesUsed, catalog.audioRetentionDays(plan), plan.has(Entitlement.AUDIO_REPLAY), ent, notice,
                sub.getProvider());
    }

    // ---- licenças das equipes ----

    /**
     * Distribui as licenças da assinatura de equipe: a dona primeiro, depois os membros por ordem de entrada,
     * até o limite. Se as licenças diminuíram, tira as dos últimos. Devolve quem mudou de situação.
     */
    @Transactional
    public Set<Long> syncSeats(Subscription sub) {
        Set<Long> touched = new HashSet<>();
        if (!sub.isTeam()) return touched;
        long teamId = sub.getOwnerId();
        List<Long> current = seats.userIdsOf(teamId);
        touched.addAll(current);
        if (!sub.grantsPlan()) return touched;
        List<TeamMember> ordered = members.findByTeamIdOrderByIdAsc(teamId).stream()
                .sorted(Comparator.comparing((TeamMember m) -> !m.isOwner())).toList();
        Set<Long> keep = new HashSet<>();
        for (TeamMember m : ordered) {
            if (keep.size() >= sub.getSeats()) break;
            keep.add(m.getUserId());
        }
        for (Long userId : current) {
            if (!keep.contains(userId)) seats.deleteByTeamIdAndUserId(teamId, userId);
        }
        for (Long userId : keep) {
            if (!current.contains(userId)) seats.assign(teamId, userId);
        }
        touched.addAll(keep);
        return touched;
    }

    /** Quem entra numa equipe com assinatura ganha licença se ainda houver. */
    @Transactional
    public void onMemberJoined(long teamId, long userId) {
        subscriptions.findCurrent(Subscription.TEAM, teamId).filter(Subscription::grantsPlan).ifPresent(sub -> {
            if (!seats.existsByTeamIdAndUserId(teamId, userId) && seats.countByTeamId(teamId) < sub.getSeats()) {
                seats.assign(teamId, userId);
            }
        });
    }

    /** Quem sai da equipe devolve a licença (a próxima pessoa que entrar a recebe). */
    @Transactional
    public void onMemberRemoved(long teamId, long userId) {
        seats.deleteByTeamIdAndUserId(teamId, userId);
    }

    /** A equipe é do usuário? Usado na compra. */
    public Optional<Team> ownedTeam(long userId, long teamId) {
        return teams.findById(teamId).filter(t -> t.getOwnerId().equals(userId));
    }
}
