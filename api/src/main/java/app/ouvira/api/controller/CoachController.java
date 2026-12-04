package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.CoachReportResponse;
import app.ouvira.api.dto.CoachTrendsResponse;
import app.ouvira.api.service.CoachService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CoachController {

    private final CoachService coach;

    public CoachController(CoachService coach) {
        this.coach = coach;
    }

    @GetMapping("/api/meetings/{id}/coach")
    public CoachReportResponse report(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return coach.report(user.id(), id);
    }

    @GetMapping("/api/me/coach/trends")
    public CoachTrendsResponse trends(@AuthenticationPrincipal AuthUser user) {
        return coach.trends(user.id());
    }
}
