package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.PlanResponse;
import app.ouvira.api.dto.SubscriptionResponse;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.BillingInterval;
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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlanServiceTest {

    SubscriptionRepository subs = mock(SubscriptionRepository.class);
    SeatAssignmentRepository seats = mock(SeatAssignmentRepository.class);
    TeamMemberRepository members = mock(TeamMemberRepository.class);
    TeamRepository teams = mock(TeamRepository.class);
    AppUserRepository users = mock(AppUserRepository.class);
    UsageService usage = mock(UsageService.class);
    PlanService service;

    @BeforeEach
    void setUp() {
        service = new PlanService(subs, seats, members, teams, users, usage, PlanCatalog.defaults());
        when(subs.findCurrent(any(), any())).thenReturn(Optional.empty());
        when(subs.findTeamPlansWithSeat(any())).thenReturn(List.of());
    }

    private Subscription sub(String type, long owner, Plan plan, String status, int seatsCount) {
        return new Subscription(type, owner, plan, BillingInterval.MENSAL, status, seatsCount, "stripe");
    }

    @Test
    void semAssinaturaEGratis() {
        assertEquals(Plan.FREE, service.planOf(1L));
        assertFalse(service.has(1L, Entitlement.AUDIO_REPLAY));
        assertEquals(300, service.monthlyMinutes(1L));
        assertEquals(7, service.audioRetentionDays(1L));
        assertTrue(service.entitlements(1L).isEmpty());
    }

    @Test
    void proTemAudioPorUmAnoEMinutosDoPlano() {
        when(subs.findCurrent(Subscription.USER, 1L)).thenReturn(Optional.of(sub("USER", 1, Plan.PRO, Subscription.ATIVA, 1)));
        assertEquals(Plan.PRO, service.planOf(1L));
        assertTrue(service.has(1L, Entitlement.AUDIO_REPLAY));
        assertTrue(service.has(1L, Entitlement.BOT));
        assertFalse(service.has(1L, Entitlement.WORKSPACE));
        assertEquals(1200, service.monthlyMinutes(1L));
        assertEquals(365, service.audioRetentionDays(1L));
    }

    @Test
    void emAtrasoAindaDaOPlanoMasCanceladaOuIncompletaNao() {
        when(subs.findCurrent(Subscription.USER, 1L)).thenReturn(Optional.of(sub("USER", 1, Plan.PRO, Subscription.EM_ATRASO, 1)));
        assertEquals(Plan.PRO, service.planOf(1L));
        when(subs.findCurrent(Subscription.USER, 1L)).thenReturn(Optional.of(sub("USER", 1, Plan.PRO, Subscription.INCOMPLETA, 1)));
        assertEquals(Plan.FREE, service.planOf(1L));
        when(subs.findCurrent(Subscription.USER, 1L)).thenReturn(Optional.of(sub("USER", 1, Plan.PRO, Subscription.CANCELADA, 1)));
        assertEquals(Plan.FREE, service.planOf(1L));
    }

    @Test
    void licencaDeEquipeVenceOPessoalMaisFraco() {
        when(subs.findCurrent(Subscription.USER, 1L)).thenReturn(Optional.of(sub("USER", 1, Plan.PRO, Subscription.ATIVA, 1)));
        when(subs.findTeamPlansWithSeat(1L)).thenReturn(List.of(sub("TEAM", 50, Plan.EQUIPE, Subscription.ATIVA, 3)));
        PlanService.Effective eff = service.effective(1L);
        assertEquals(Plan.EQUIPE, eff.plan());
        assertTrue(eff.subscription().isTeam());
        assertTrue(service.has(1L, Entitlement.WORKSPACE));
        assertEquals(2400, service.monthlyMinutes(1L));
    }

    @Test
    void catalogoTemOsQuatroPlanosComOsPrecosAprovados() {
        List<PlanResponse> catalog = service.catalog();
        assertEquals(List.of("FREE", "PRO", "EQUIPE", "EMPRESA"), catalog.stream().map(PlanResponse::code).toList());
        PlanResponse pro = catalog.get(1);
        assertEquals(3900, pro.priceMonthlyCents());
        assertEquals(2900, pro.priceAnnualCents());
        assertEquals(1, pro.minSeats());
        assertEquals(1200, pro.monthlyMinutes());
        assertEquals(365, pro.audioRetentionDays());
        assertEquals(5900, catalog.get(2).priceMonthlyCents());
        assertEquals(4500, catalog.get(2).priceAnnualCents());
        assertEquals(3, catalog.get(2).minSeats());
        assertEquals(8900, catalog.get(3).priceMonthlyCents());
        assertEquals(6900, catalog.get(3).priceAnnualCents());
        assertEquals(10, catalog.get(3).minSeats());
        assertFalse(catalog.get(0).audioReplay());
        assertEquals(7, catalog.get(0).audioRetentionDays());
    }

    @Test
    void minutosDosPlanosSaoConfiguraveis() {
        PlanService custom = new PlanService(subs, seats, members, teams, users, usage,
                new PlanCatalog(100, 500, 900, 4000, 3, 180));
        assertEquals(100, custom.monthlyMinutes(1L));
        assertEquals(3, custom.audioRetentionDays(1L));
        assertEquals(180, custom.audioRetentionDays(Plan.PRO));
    }

    @Test
    void assinaturaMostraAvisoDoAudioEncurtadoNoGratis() {
        AppUser user = new AppUser("a@b.c");
        user.setAudioShortenedAt(Instant.parse("2026-12-07T12:00:00Z"));
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(usage.secondsUsedThisMonth(1L)).thenReturn(600L);
        SubscriptionResponse r = service.subscription(1L);
        assertEquals("FREE", r.plan());
        assertEquals(10, r.minutesUsed());
        assertFalse(r.audioReplay());
        assertNotNull(r.audioNotice());
        assertNull(r.source());
    }

    @Test
    void assinaturaDeEquipeMostraLicencasEQuemGerencia() {
        Subscription team = sub("TEAM", 50, Plan.EQUIPE, Subscription.ATIVA, 5);
        when(subs.findTeamPlansWithSeat(2L)).thenReturn(List.of(team));
        Team t = new Team("Produto", 1L);
        when(teams.findById(50L)).thenReturn(Optional.of(t));
        when(seats.countByTeamId(50L)).thenReturn(4L);
        SubscriptionResponse r = service.subscription(2L);
        assertEquals("EQUIPE", r.source());
        assertEquals(5, r.seats());
        assertEquals(4, r.seatsUsed());
        assertFalse(r.canManage());   // quem não é dono da equipe não administra a cobrança
        assertEquals(t.getPublicId(), r.teamId());
    }

    @Test
    void syncSeatsDaPrioridadeADonaELimitaPelasLicencas() {
        Subscription team = sub("TEAM", 50, Plan.EQUIPE, Subscription.ATIVA, 2);
        when(seats.userIdsOf(50L)).thenReturn(List.of(4L));
        TeamMember m1 = new TeamMember(50L, 2L, TeamMember.MEMBRO);
        TeamMember dona = new TeamMember(50L, 1L, TeamMember.DONO);
        TeamMember m3 = new TeamMember(50L, 4L, TeamMember.MEMBRO);
        when(members.findByTeamIdOrderByIdAsc(50L)).thenReturn(List.of(m1, dona, m3));

        Set<Long> touched = service.syncSeats(team);

        verify(seats).deleteByTeamIdAndUserId(50L, 4L);   // não coube
        verify(seats, times(2)).assign(eq(50L), anyLong());   // dona e o primeiro membro
        assertEquals(Set.of(1L, 2L, 4L), touched);
    }

    @Test
    void entrarNaEquipeComLicencaLivreGanhaLicenca() {
        Subscription team = sub("TEAM", 50, Plan.EQUIPE, Subscription.ATIVA, 3);
        when(subs.findCurrent(Subscription.TEAM, 50L)).thenReturn(Optional.of(team));
        when(seats.countByTeamId(50L)).thenReturn(2L);
        service.onMemberJoined(50L, 9L);
        verify(seats).assign(50L, 9L);

        reset(seats);
        when(seats.countByTeamId(50L)).thenReturn(3L);
        service.onMemberJoined(50L, 10L);
        verify(seats, never()).assign(anyLong(), anyLong());
    }

    @Test
    void assinaturaNaoPodeSerSomenteLeituraPoisZeraOUsoDoMesNoBanco() throws Exception {
        // secondsUsedThisMonth faz UPDATE; em transação readOnly o Postgres responde 25006 e a API dava 500.
        var tx = PlanService.class.getMethod("subscription", long.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertNotNull(tx);
        assertFalse(tx.readOnly());
    }
}
