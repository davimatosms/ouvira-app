package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.service.MeetingService;
import app.ouvira.api.service.PublicIds;
import app.ouvira.api.service.TaskService;
import app.ouvira.api.service.TeamService;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Listagens com {@code ?scope=minhas|equipe:{id}}. Só casa quando o parâmetro {@code scope} vem na URL
 * (as rotas sem ele continuam nos controllers de sempre). Sem o parâmetro, o padrão é {@code minhas}.
 */
@RestController
public class ScopeController {

    private static final Pattern TEAM_SCOPE = Pattern.compile(
            "equipe:(\\d{1,18}|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})");

    private final MeetingService meetings;
    private final TaskService tasks;
    private final TeamService teams;
    private final PublicIds ids;

    public ScopeController(MeetingService meetings, TaskService tasks, TeamService teams, PublicIds ids) {
        this.ids = ids;
        this.meetings = meetings;
        this.tasks = tasks;
        this.teams = teams;
    }

    /** {@code minhas}: lista de {@code MeetingSummaryResponse}; {@code equipe:{id}}: lista de {@code TeamMeetingResponse}. */
    @GetMapping(path = "/api/meetings", params = "scope")
    public List<?> meetings(@AuthenticationPrincipal AuthUser user, @RequestParam("scope") String scope,
                            @RequestParam(value = "q", required = false) String q,
                            @RequestParam(value = "status", required = false) String status) {
        String rawTeam = teamId(scope);
        return rawTeam == null ? meetings.list(user.id(), q, status) : teams.meetings(user.id(), ids.team(rawTeam), q, status);
    }

    @GetMapping(path = "/api/tasks", params = "scope")
    public List<TaskResponse> tasks(@AuthenticationPrincipal AuthUser user, @RequestParam("scope") String scope,
                                    @RequestParam(value = "done", required = false) Boolean done) {
        String rawTeam = teamId(scope);
        return rawTeam == null ? tasks.list(user.id(), done) : teams.tasks(user.id(), ids.team(rawTeam), done);
    }

    /** {@code null} = minhas; senão o id da equipe como veio (UUID, ou número na transição do #161). */
    static String teamId(String scope) {
        String s = scope == null ? "" : scope.trim().toLowerCase();
        if (s.isEmpty() || s.equals("minhas")) return null;
        Matcher m = TEAM_SCOPE.matcher(s);
        if (m.matches()) return m.group(1);
        throw new BadRequestException("Escopo inválido. Use minhas ou equipe:{id}.");
    }
}
