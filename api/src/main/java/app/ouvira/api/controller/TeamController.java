package app.ouvira.api.controller;

import app.ouvira.api.service.PublicIds;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.MeetingShareResponse;
import app.ouvira.api.dto.TeamInviteRequest;
import app.ouvira.api.dto.TeamInviteResponse;
import app.ouvira.api.dto.TeamMeetingResponse;
import app.ouvira.api.dto.TeamMemberResponse;
import app.ouvira.api.dto.TeamRequest;
import app.ouvira.api.dto.TeamResponse;
import app.ouvira.api.service.TeamService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Pastas de equipe: equipes, membros, convites e reuniões compartilhadas. Quem não é membro recebe 404. */
@RestController
public class TeamController {

    private final PublicIds ids;

    private final TeamService teams;

    public TeamController(TeamService teams, PublicIds ids) {
        this.ids = ids;
        this.teams = teams;
    }

    @PostMapping("/api/teams")
    public ResponseEntity<TeamResponse> create(@AuthenticationPrincipal AuthUser user,
                                               @Valid @RequestBody TeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teams.create(user.id(), request.name()));
    }

    @GetMapping("/api/teams")
    public List<TeamResponse> list(@AuthenticationPrincipal AuthUser user) {
        return teams.list(user.id());
    }

    @GetMapping("/api/teams/{id}")
    public TeamResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return teams.get(user.id(), id);
    }

    @PatchMapping("/api/teams/{id}")
    public TeamResponse rename(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                               @Valid @RequestBody TeamRequest request) {
        return teams.rename(user.id(), id, request.name());
    }

    @DeleteMapping("/api/teams/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        teams.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/teams/{id}/members")
    public List<TeamMemberResponse> members(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return teams.members(user.id(), id);
    }

    /** O dono remove qualquer membro; cada membro pode remover a si mesmo (sair). */
    @DeleteMapping("/api/teams/{id}/members/{userId}")
    public ResponseEntity<Void> removeMember(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                                             @PathVariable long userId) {
        teams.removeMember(user.id(), id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/teams/{id}/invites")
    public ResponseEntity<TeamInviteResponse> invite(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                                                     @Valid @RequestBody TeamInviteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teams.invite(user.id(), id, request.email()));
    }

    @GetMapping("/api/teams/{id}/invites")
    public List<TeamInviteResponse> pendingInvites(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return teams.pendingInvites(user.id(), id);
    }

    @DeleteMapping("/api/teams/{id}/invites/{inviteId}")
    public ResponseEntity<Void> cancelInvite(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                                             @PathVariable long inviteId) {
        teams.cancelInvite(user.id(), id, inviteId);
        return ResponseEntity.noContent().build();
    }

    /** Convites pendentes para o e-mail de quem está logado. */
    @GetMapping("/api/me/team-invites")
    public List<TeamInviteResponse> myInvites(@AuthenticationPrincipal AuthUser user) {
        return teams.myInvites(user.id());
    }

    @PostMapping("/api/team-invites/{inviteId}/accept")
    public TeamResponse accept(@AuthenticationPrincipal AuthUser user, @PathVariable long inviteId) {
        return teams.accept(user.id(), inviteId);
    }

    @PostMapping("/api/team-invites/{inviteId}/decline")
    public ResponseEntity<Void> decline(@AuthenticationPrincipal AuthUser user, @PathVariable long inviteId) {
        teams.decline(user.id(), inviteId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/teams/{id}/meetings")
    public List<TeamMeetingResponse> meetings(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                                              @RequestParam(value = "q", required = false) String q,
                                              @RequestParam(value = "status", required = false) String status) {
        return teams.meetings(user.id(), id, q, status);
    }

    @PostMapping("/api/meetings/{meetingId}/teams/{teamId}")
    public MeetingShareResponse share(@AuthenticationPrincipal AuthUser user, @PathVariable("meetingId") String rawMeetingId,
                                      @PathVariable long teamId) {
        long meetingId = ids.meeting(rawMeetingId);
        return teams.share(user.id(), meetingId, teamId);
    }

    @DeleteMapping("/api/meetings/{meetingId}/teams/{teamId}")
    public ResponseEntity<Void> unshare(@AuthenticationPrincipal AuthUser user, @PathVariable("meetingId") String rawMeetingId,
                                        @PathVariable long teamId) {
        long meetingId = ids.meeting(rawMeetingId);
        teams.unshare(user.id(), meetingId, teamId);
        return ResponseEntity.noContent().build();
    }

    /** Equipes com as quais a reunião está compartilhada (só a dona). */
    @GetMapping("/api/meetings/{meetingId}/teams")
    public List<MeetingShareResponse> sharesOf(@AuthenticationPrincipal AuthUser user, @PathVariable("meetingId") String rawMeetingId) {
        long meetingId = ids.meeting(rawMeetingId);
        return teams.sharesOf(user.id(), meetingId);
    }
}
