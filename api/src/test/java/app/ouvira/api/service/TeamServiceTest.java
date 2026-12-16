package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.ForbiddenException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingTeam;
import app.ouvira.api.model.Team;
import app.ouvira.api.model.TeamInvite;
import app.ouvira.api.model.TeamMember;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.MeetingTeamRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.TaskRepository;
import app.ouvira.api.repository.TeamInviteRepository;
import app.ouvira.api.repository.TeamMemberRepository;
import app.ouvira.api.repository.TeamRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Autorização das equipes: dono = 1, membro = 2, de fora = 3. */
class TeamServiceTest {

    static final long DONO = 1, MEMBRO = 2, FORA = 3, OUTRO = 9, TEAM = 50, MEETING = 70;

    TeamRepository teams = mock(TeamRepository.class);
    TeamMemberRepository members = mock(TeamMemberRepository.class);
    TeamInviteRepository invites = mock(TeamInviteRepository.class);
    MeetingTeamRepository shares = mock(MeetingTeamRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    AppUserRepository users = mock(AppUserRepository.class);
    EmailSender email = mock(EmailSender.class);
    PlanService plans = mock(PlanService.class);
    TeamService service;

    @BeforeEach
    void setUp() {
        service = new TeamService(teams, members, invites, shares, meetings, speakers, tasks, users, email,
                Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC), plans, "http://app");
        Team team = spy(new Team("Produto", DONO));
        doReturn(TEAM).when(team).getId();
        when(teams.findById(TEAM)).thenReturn(Optional.of(team));
        when(members.findByTeamIdAndUserId(TEAM, DONO)).thenReturn(Optional.of(new TeamMember(TEAM, DONO, TeamMember.DONO)));
        when(members.findByTeamIdAndUserId(TEAM, MEMBRO)).thenReturn(Optional.of(new TeamMember(TEAM, MEMBRO, TeamMember.MEMBRO)));
        when(members.findByTeamIdAndUserId(TEAM, OUTRO)).thenReturn(Optional.of(new TeamMember(TEAM, OUTRO, TeamMember.MEMBRO)));
        when(members.findByTeamIdAndUserId(TEAM, FORA)).thenReturn(Optional.empty());
    }

    private Meeting meeting(long ownerId) {
        Meeting m = spy(new Meeting(ownerId, "Daily", "geral", "upload"));
        doReturn(MEETING).when(m).getId();
        return m;
    }

    @Test
    void quemNaoEMembroRecebe404EmTudo() {
        assertThrows(NotFoundException.class, () -> service.get(FORA, TEAM));
        assertThrows(NotFoundException.class, () -> service.members(FORA, TEAM));
        assertThrows(NotFoundException.class, () -> service.meetings(FORA, TEAM, null, null));
        assertThrows(NotFoundException.class, () -> service.tasks(FORA, TEAM, null));
        assertThrows(NotFoundException.class, () -> service.rename(FORA, TEAM, "X"));
        assertThrows(NotFoundException.class, () -> service.delete(FORA, TEAM));
        assertThrows(NotFoundException.class, () -> service.invite(FORA, TEAM, "a@x.com"));
        assertThrows(NotFoundException.class, () -> service.removeMember(FORA, TEAM, MEMBRO));
        assertThrows(NotFoundException.class, () -> service.unshare(FORA, MEETING, TEAM));
        verify(teams, never()).delete(any());
    }

    @Test
    void membroNaoApagaNemRenomeiaNemConvida() {
        assertThrows(ForbiddenException.class, () -> service.delete(MEMBRO, TEAM));
        assertThrows(ForbiddenException.class, () -> service.rename(MEMBRO, TEAM, "X"));
        assertThrows(ForbiddenException.class, () -> service.invite(MEMBRO, TEAM, "a@x.com"));
        assertThrows(ForbiddenException.class, () -> service.pendingInvites(MEMBRO, TEAM));
        assertThrows(ForbiddenException.class, () -> service.cancelInvite(MEMBRO, TEAM, 1));
        verify(teams, never()).delete(any());
        verify(invites, never()).save(any());
    }

    @Test
    void donoApagaMembroLeEPodeSair() {
        service.delete(DONO, TEAM);
        verify(teams).delete(any(Team.class));
        assertDoesNotThrow(() -> service.members(MEMBRO, TEAM));
        assertDoesNotThrow(() -> service.meetings(MEMBRO, TEAM, null, null));
        service.removeMember(MEMBRO, TEAM, MEMBRO);                       // sair
        verify(shares).deleteSharedBy(TEAM, MEMBRO);
        verify(members).delete(any(TeamMember.class));
    }

    @Test
    void membroNaoRemoveOutroMembroEDonoNaoSai() {
        assertThrows(ForbiddenException.class, () -> service.removeMember(MEMBRO, TEAM, OUTRO));
        assertThrows(ConflictException.class, () -> service.removeMember(DONO, TEAM, DONO));
        verify(members, never()).delete(any(TeamMember.class));
        service.removeMember(DONO, TEAM, OUTRO);
        verify(members, times(1)).delete(any(TeamMember.class));
    }

    @Test
    void conviteDoDonoNormalizaEmailERejeitaDuplicado() {
        when(users.findByEmail("bia@x.com")).thenReturn(Optional.empty());
        when(users.findById(DONO)).thenReturn(Optional.of(new AppUser("dono@x.com")));
        when(invites.save(any(TeamInvite.class))).thenAnswer(i -> i.getArgument(0));

        var r = service.invite(DONO, TEAM, " Bia@X.com ");

        assertEquals("bia@x.com", r.email());
        assertEquals("pendente", r.status());
        verify(email).sendTeamInvite(eq("bia@x.com"), eq("Produto"), eq("dono@x.com"), anyString());

        when(invites.existsByTeamIdAndEmailAndStatus(TEAM, "bia@x.com", "pendente")).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.invite(DONO, TEAM, "bia@x.com"));
    }

    @Test
    void conviteDeQuemJaEstaNaEquipeEConflito() {
        AppUser membro = spy(new AppUser("m@x.com"));
        doReturn(MEMBRO).when(membro).getId();
        when(users.findByEmail("m@x.com")).thenReturn(Optional.of(membro));
        assertThrows(ConflictException.class, () -> service.invite(DONO, TEAM, "m@x.com"));
    }

    @Test
    void soQuemRecebeOConviteAceitaORecusa() {
        TeamInvite invite = new TeamInvite(TEAM, "bia@x.com", DONO);
        when(invites.findById(9L)).thenReturn(Optional.of(invite));
        AppUser bia = spy(new AppUser("Bia@x.com"));
        doReturn(FORA).when(bia).getId();
        when(users.findById(FORA)).thenReturn(Optional.of(bia));
        when(users.findById(77L)).thenReturn(Optional.of(new AppUser("outra@x.com")));

        assertThrows(NotFoundException.class, () -> service.accept(77L, 9));
        assertThrows(NotFoundException.class, () -> service.decline(77L, 9));
        assertTrue(invite.isPending());

        when(members.findByTeamIdAndUserId(TEAM, FORA)).thenReturn(Optional.empty(),
                Optional.of(new TeamMember(TEAM, FORA, "membro")));
        when(members.findByTeamIdOrderByIdAsc(TEAM)).thenReturn(List.of());
        service.accept(FORA, 9);
        assertEquals("aceito", invite.getStatus());
        verify(members).save(any(TeamMember.class));
        assertThrows(NotFoundException.class, () -> service.accept(FORA, 9));   // já respondido
    }

    @Test
    void soADonaDaReuniaoCompartilhaEPrecisaSerDaEquipe() {
        when(meetings.findByIdAndOwnerId(MEETING, FORA)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.share(FORA, MEETING, TEAM));      // reunião não é dela

        Meeting m = meeting(MEMBRO);
        when(meetings.findByIdAndOwnerId(MEETING, MEMBRO)).thenReturn(Optional.of(m));
        when(shares.findByMeetingIdAndTeamId(MEETING, TEAM)).thenReturn(Optional.empty());
        when(shares.save(any(MeetingTeam.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(teams.findById(TEAM).orElseThrow().getPublicId(), service.share(MEMBRO, MEETING, TEAM).teamId());

        Meeting deFora = meeting(FORA);
        when(meetings.findByIdAndOwnerId(MEETING, FORA)).thenReturn(Optional.of(deFora));
        assertThrows(NotFoundException.class, () -> service.share(FORA, MEETING, TEAM));      // dona, mas fora da equipe
    }

    @Test
    void retirarCompartilhamento() {
        MeetingTeam link = new MeetingTeam(MEETING, TEAM, 99L);
        when(shares.findByMeetingIdAndTeamId(MEETING, TEAM)).thenReturn(Optional.of(link));
        when(meetings.findByIdAndOwnerId(MEETING, MEMBRO)).thenReturn(Optional.empty());
        assertThrows(ForbiddenException.class, () -> service.unshare(MEMBRO, MEETING, TEAM));   // membro qualquer
        service.unshare(DONO, MEETING, TEAM);                                                   // dono da equipe
        verify(shares).delete(link);
    }
}
