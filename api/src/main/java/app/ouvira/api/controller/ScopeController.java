package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.service.MeetingService;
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

    private static final Pattern TEAM_SCOPE = Pattern.compile("equipe:(\\d{1,18})");

    private final MeetingService meetings;
    private final TaskService tasks;
    private final TeamService teams;

    public ScopeController(MeetingService meetings, TaskService tasks, TeamService teams) {
        this.meetings = meetings;
        this.tasks = tasks;
        this.teams = teams;
    }

    /** {@code minhas}: lista de {@code MeetingSummaryResponse}; {@code equipe:{id}}: lista de {@code TeamMeetingResponse}. */
    @GetMapping(path = "/api/meetings", params = "scope")
    public List<?> meetings(@AuthenticationPrincipal AuthUser user, @RequestParam("scope") String scope,
                            @RequestParam(value = "q", required = false) String q,
                            @RequestParam(value = "status", required = false) String status) {
        Long teamId = teamId(scope);
        return teamId == null ? meetings.list(user.id(), q, status) : teams.meetings(user.id(), teamId, q, status);
    }

    @GetMapping(path = "/api/tasks", params = "scope")
    public List<TaskResponse> tasks(@AuthenticationPrincipal AuthUser user, @RequestParam("scope") String scope,
                                    @RequestParam(value = "done", required = false) Boolean done) {
        Long teamId = teamId(scope);
        return teamId == null ? tasks.list(user.id(), done) : teams.tasks(user.id(), teamId, done);
    }

    /** {@code null} = minhas. */
    static Long teamId(String scope) {
        String s = scope == null ? "" : scope.trim().toLowerCase();
        if (s.isEmpty() || s.equals("minhas")) return null;
        Matcher m = TEAM_SCOPE.matcher(s);
        if (m.matches()) return Long.parseLong(m.group(1));
        throw new BadRequestException("Escopo inválido. Use minhas ou equipe:{id}.");
    }
}
