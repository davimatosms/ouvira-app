package app.ouvira.api.service;

import app.ouvira.api.dto.MeetingShareResponse;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.dto.TeamInviteResponse;
import app.ouvira.api.dto.TeamMeetingResponse;
import app.ouvira.api.dto.TeamMemberResponse;
import app.ouvira.api.dto.TeamResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.ForbiddenException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingTeam;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Task;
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
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pastas de equipe. Regras de acesso:
 * <ul>
 *   <li>quem não é membro recebe 404 em tudo (não revela que a equipe existe);</li>
 *   <li>membro lê as reuniões compartilhadas (transcrição, resumo, tarefas); só o dono da equipe a renomeia,
 *       apaga, convida e remove os outros;</li>
 *   <li>só a dona da reunião a compartilha; o áudio nunca é compartilhado (ver {@link MeetingAccess}).</li>
 * </ul>
 */
@Service
public class TeamService {

    private static final Logger log = LoggerFactory.getLogger(TeamService.class);

    private final TeamRepository teams;
    private final TeamMemberRepository members;
    private final TeamInviteRepository invites;
    private final MeetingTeamRepository shares;
    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final TaskRepository tasks;
    private final AppUserRepository users;
    private final EmailSender email;
    private final Clock clock;
    private final String appUrl;
    private final PlanService plans;

    public TeamService(TeamRepository teams, TeamMemberRepository members, TeamInviteRepository invites,
                       MeetingTeamRepository shares, MeetingRepository meetings, SpeakerRepository speakers,
                       TaskRepository tasks, AppUserRepository users, EmailSender email, Clock clock,
                       PlanService plans,
                       @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.plans = plans;
        this.teams = teams;
        this.members = members;
        this.invites = invites;
        this.shares = shares;
        this.meetings = meetings;
        this.speakers = speakers;
        this.tasks = tasks;
        this.users = users;
        this.email = email;
        this.clock = clock;
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    // ---- equipes ----

    @Transactional
    public TeamResponse create(long userId, String name) {
        Team team = teams.save(new Team(name.trim(), userId));
        members.save(new TeamMember(team.getId(), userId, TeamMember.DONO));
        return new TeamResponse(team.getPublicId(), team.getName(), TeamMember.DONO, 1, orNow(team.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> list(long userId) {
        List<Team> mine = teams.findAllOfUser(userId);
        if (mine.isEmpty()) return List.of();
        Map<Long, List<TeamMember>> byTeam = members.findByTeamIdIn(mine.stream().map(Team::getId).toList()).stream()
                .collect(Collectors.groupingBy(TeamMember::getTeamId));
        return mine.stream().map(t -> {
            List<TeamMember> all = byTeam.getOrDefault(t.getId(), List.of());
            String role = all.stream().filter(m -> m.getUserId().equals(userId)).map(TeamMember::getRole)
                    .findFirst().orElse(TeamMember.MEMBRO);
            return new TeamResponse(t.getPublicId(), t.getName(), role, all.size(), t.getCreatedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public TeamResponse get(long userId, long teamId) {
        TeamMember me = member(userId, teamId);
        Team team = team(teamId);
        return new TeamResponse(team.getPublicId(), team.getName(), me.getRole(),
                members.findByTeamIdOrderByIdAsc(teamId).size(), team.getCreatedAt());
    }

    @Transactional
    public TeamResponse rename(long userId, long teamId, String name) {
        requireOwner(member(userId, teamId));
        Team team = team(teamId);
        team.setName(name.trim());
        return new TeamResponse(team.getPublicId(), team.getName(), TeamMember.DONO,
                members.findByTeamIdOrderByIdAsc(teamId).size(), team.getCreatedAt());
    }

    /** O banco leva junto membros, convites e compartilhamentos (ON DELETE CASCADE); as reuniões continuam de quem gravou. */
    @Transactional
    public void delete(long userId, long teamId) {
        requireOwner(member(userId, teamId));
        teams.delete(team(teamId));
    }

    // ---- membros ----

    @Transactional(readOnly = true)
    public List<TeamMemberResponse> members(long userId, long teamId) {
        member(userId, teamId);
        List<TeamMember> all = members.findByTeamIdOrderByIdAsc(teamId);
        Map<Long, AppUser> byId = usersById(all.stream().map(TeamMember::getUserId).toList());
        return all.stream().map(m -> {
            AppUser u = byId.get(m.getUserId());
            return new TeamMemberResponse(u == null ? null : u.getPublicId(), u == null ? null : u.getName(),
                    u == null ? null : u.getEmail(), m.getRole(), m.getJoinedAt());
        }).toList();
    }

    /** O dono tira qualquer membro; cada membro pode sair (remover a si mesmo). O dono não sai: apaga a equipe. */
    @Transactional
    public void removeMember(long userId, long teamId, long targetUserId) {
        TeamMember me = member(userId, teamId);
        TeamMember target = members.findByTeamIdAndUserId(teamId, targetUserId)
                .orElseThrow(() -> new NotFoundException("Essa pessoa não está na equipe."));
        if (target.isOwner()) {
            throw new ConflictException("O dono não pode sair da equipe. Apague a equipe se não precisar mais dela.");
        }
        if (targetUserId != userId) requireOwner(me);
        shares.deleteSharedBy(teamId, targetUserId);
        members.delete(target);
        plans.onMemberRemoved(teamId, targetUserId);
    }

    // ---- convites ----

    @Transactional
    public TeamInviteResponse invite(long userId, long teamId, String rawEmail) {
        requireOwner(member(userId, teamId));
        String to = rawEmail.trim().toLowerCase(Locale.ROOT);
        boolean already = users.findByEmail(to)
                .flatMap(u -> members.findByTeamIdAndUserId(teamId, u.getId())).isPresent();
        if (already) throw new ConflictException("Essa pessoa já está na equipe.");
        if (invites.existsByTeamIdAndEmailAndStatus(teamId, to, TeamInvite.PENDENTE)) {
            throw new ConflictException("Já existe um convite pendente para esse e-mail.");
        }
        TeamInvite invite = invites.save(new TeamInvite(teamId, to, userId));
        Team team = team(teamId);
        String inviter = users.findById(userId).map(this::displayName).orElse("Alguém");
        try {
            email.sendTeamInvite(to, team.getName(), inviter, appUrl + "/app");
        } catch (RuntimeException e) {
            log.warn("Não consegui enviar o e-mail do convite {}: {}", invite.getId(), e.getMessage());
        }
        return new TeamInviteResponse(invite.getPublicId(), team.getPublicId(), team.getName(), to, invite.getStatus(), inviter,
                orNow(invite.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public List<TeamInviteResponse> pendingInvites(long userId, long teamId) {
        requireOwner(member(userId, teamId));
        Team team = team(teamId);
        return invites.findByTeamIdAndStatusOrderByIdDesc(teamId, TeamInvite.PENDENTE).stream()
                .map(i -> toResponse(i, team, inviterName(i))).toList();
    }

    @Transactional
    public void cancelInvite(long userId, long teamId, long inviteId) {
        requireOwner(member(userId, teamId));
        TeamInvite invite = invites.findByIdAndTeamId(inviteId, teamId)
                .filter(TeamInvite::isPending)
                .orElseThrow(() -> new NotFoundException("Convite não encontrado."));
        invites.delete(invite);
    }

    /** Convites pendentes endereçados ao e-mail de quem pediu. */
    @Transactional(readOnly = true)
    public List<TeamInviteResponse> myInvites(long userId) {
        AppUser me = user(userId);
        return invites.findByEmailAndStatusOrderByIdDesc(me.getEmail().toLowerCase(Locale.ROOT), TeamInvite.PENDENTE)
                .stream().map(i -> toResponse(i, teams.findById(i.getTeamId()).orElse(null),
                        inviterName(i))).toList();
    }

    @Transactional
    public TeamResponse accept(long userId, long inviteId) {
        TeamInvite invite = myPending(userId, inviteId);
        invite.respond(TeamInvite.ACEITO, OffsetDateTime.now(clock));
        if (members.findByTeamIdAndUserId(invite.getTeamId(), userId).isEmpty()) {
            members.save(new TeamMember(invite.getTeamId(), userId, TeamMember.MEMBRO));
            plans.onMemberJoined(invite.getTeamId(), userId);
        }
        return get(userId, invite.getTeamId());
    }

    @Transactional
    public void decline(long userId, long inviteId) {
        myPending(userId, inviteId).respond(TeamInvite.RECUSADO, OffsetDateTime.now(clock));
    }

    // ---- reuniões compartilhadas ----

    @Transactional
    public MeetingShareResponse share(long userId, long meetingId, long teamId) {
        Meeting meeting = meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        member(userId, teamId);
        Team team = team(teamId);
        MeetingTeam link = shares.findByMeetingIdAndTeamId(meetingId, teamId)
                .orElseGet(() -> shares.save(new MeetingTeam(meeting.getId(), teamId, userId)));
        return new MeetingShareResponse(meeting.getPublicId(), team.getPublicId(), team.getName(), orNow(link.getSharedAt()));
    }

    /** Quem compartilhou, a dona da reunião ou o dono da equipe pode retirar. */
    @Transactional
    public void unshare(long userId, long meetingId, long teamId) {
        TeamMember me = member(userId, teamId);
        MeetingTeam link = shares.findByMeetingIdAndTeamId(meetingId, teamId)
                .orElseThrow(() -> new NotFoundException("Esta reunião não está compartilhada com a equipe."));
        boolean meetingOwner = meetings.findByIdAndOwnerId(meetingId, userId).isPresent();
        if (!me.isOwner() && !meetingOwner && !link.getSharedBy().equals(userId)) {
            throw new ForbiddenException("Só quem compartilhou a reunião ou o dono da equipe pode retirá-la.");
        }
        shares.delete(link);
    }

    /** Equipes com as quais a reunião (da própria pessoa) está compartilhada. */
    @Transactional(readOnly = true)
    public List<MeetingShareResponse> sharesOf(long userId, long meetingId) {
        Meeting meeting = meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        List<MeetingShareResponse> out = new ArrayList<>();
        for (MeetingTeam link : shares.findByMeetingId(meetingId)) {
            teams.findById(link.getTeamId()).ifPresent(t ->
                    out.add(new MeetingShareResponse(meeting.getPublicId(), t.getPublicId(), t.getName(), link.getSharedAt())));
        }
        return out;
    }

    /** {@code GET /api/teams/{id}/meetings} e {@code ?scope=equipe:{id}}: só membros. */
    @Transactional(readOnly = true)
    public List<TeamMeetingResponse> meetings(long userId, long teamId, String q, String status) {
        member(userId, teamId);
        String query = q == null ? "" : q.trim();
        String st = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        List<Meeting> found = meetings.searchByTeam(teamId, MeetingRepository.contains(query), st);
        if (found.isEmpty()) return List.of();
        Map<Long, List<Speaker>> speakersBy = new LinkedHashMap<>();
        for (Speaker s : speakers.findByMeetingIdInOrderByIdAsc(found.stream().map(Meeting::getId).toList())) {
            speakersBy.computeIfAbsent(s.getMeetingId(), k -> new ArrayList<>()).add(s);
        }
        Map<Long, AppUser> owners = usersById(found.stream().map(Meeting::getOwnerId).distinct().toList());
        return found.stream().map(m -> {
            AppUser o = owners.get(m.getOwnerId());
            return new TeamMeetingResponse(m.getPublicId(), m.getTitle(), m.getType(), m.getDurationS(), m.getCreatedAt(),
                    m.getStatus(), SpeakerPalette.toResponses(speakersBy.getOrDefault(m.getId(), List.of())),
                    m.getOwnerId().equals(userId), o == null ? null : displayName(o));
        }).toList();
    }

    /** {@code GET /api/tasks?scope=equipe:{id}}: tarefas das reuniões da equipe (leitura; só a dona marca como feita). */
    @Transactional(readOnly = true)
    public List<TaskResponse> tasks(long userId, long teamId, Boolean done) {
        member(userId, teamId);
        List<Task> found = done == null ? tasks.findAllByTeam(teamId) : tasks.findAllByTeamAndDone(teamId, done);
        Map<Long, String> titles = new HashMap<>();
        meetings.findAllById(found.stream().map(Task::getMeetingId).collect(Collectors.toSet()))
                .forEach(m -> titles.put(m.getId(), m.getTitle()));
        return found.stream().map(t -> TaskService.toResponse(t, titles.get(t.getMeetingId()))).toList();
    }

    // ---- apoio ----

    /** Vínculo de quem pediu com a equipe; sem vínculo = 404 (a equipe "não existe" para quem é de fora). */
    private TeamMember member(long userId, long teamId) {
        return members.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new NotFoundException("Equipe não encontrada."));
    }

    private static void requireOwner(TeamMember member) {
        if (!member.isOwner()) throw new ForbiddenException("Só o dono da equipe pode fazer isso.");
    }

    private Team team(long teamId) {
        return teams.findById(teamId).orElseThrow(() -> new NotFoundException("Equipe não encontrada."));
    }

    private AppUser user(long userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
    }

    private TeamInvite myPending(long userId, long inviteId) {
        String mine = user(userId).getEmail().toLowerCase(Locale.ROOT);
        return invites.findById(inviteId)
                .filter(TeamInvite::isPending)
                .filter(i -> i.getEmail().equals(mine))
                .orElseThrow(() -> new NotFoundException("Convite não encontrado."));
    }

    private Map<Long, AppUser> usersById(List<Long> ids) {
        return users.findAllById(Set.copyOf(ids)).stream().collect(Collectors.toMap(AppUser::getId, Function.identity()));
    }

    private String displayName(AppUser u) {
        return u.getName() != null && !u.getName().isBlank() ? u.getName() : u.getEmail();
    }

    private String inviterName(TeamInvite i) {
        return users.findById(i.getInvitedBy()).map(this::displayName).orElse(null);
    }

    private static TeamInviteResponse toResponse(TeamInvite i, Team team, String inviter) {
        return new TeamInviteResponse(i.getPublicId(), team == null ? null : team.getPublicId(),
                team == null ? null : team.getName(), i.getEmail(), i.getStatus(), inviter,
                i.getCreatedAt());
    }

    /** Colunas preenchidas pelo banco (created_at) ainda vêm nulas logo depois do insert. */
    private OffsetDateTime orNow(OffsetDateTime value) {
        return value != null ? value : OffsetDateTime.now(clock);
    }
}
