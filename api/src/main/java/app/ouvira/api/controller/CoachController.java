package app.ouvira.api.controller;

import app.ouvira.api.service.PublicIds;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.CoachReportResponse;
import app.ouvira.api.dto.CoachTrendsResponse;
import app.ouvira.api.dto.CoachWeeklyTrendsResponse;
import app.ouvira.api.dto.MeetingInsightsResponse;
import app.ouvira.api.service.CoachService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CoachController {

    private final PublicIds ids;

    private final CoachService coach;

    public CoachController(CoachService coach, PublicIds ids) {
        this.ids = ids;
        this.coach = coach;
    }

    @GetMapping("/api/meetings/{id}/coach")
    public CoachReportResponse report(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return coach.report(user.id(), id);
    }

    @GetMapping("/api/me/coach/trends")
    public CoachTrendsResponse trends(@AuthenticationPrincipal AuthUser user) {
        return coach.trends(user.id());
    }

    /** Sentimento e engajamento; a dona vê por falante, membro de equipe só os agregados (ver MeetingAccess). */
    @GetMapping("/api/meetings/{id}/engajamento")
    public MeetingInsightsResponse insights(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return coach.insights(user.id(), id);
    }

    /** Coaching Trends: série semanal das últimas {@code semanas} (1 a 52, padrão 12). */
    @GetMapping("/api/me/coach/trends/semanal")
    public CoachWeeklyTrendsResponse weeklyTrends(@AuthenticationPrincipal AuthUser user,
                                                  @RequestParam(name = "semanas", defaultValue = "12") int weeks) {
        return coach.weeklyTrends(user.id(), weeks);
    }
}
