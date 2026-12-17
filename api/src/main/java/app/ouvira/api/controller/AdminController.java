package app.ouvira.api.controller;

import app.ouvira.api.dto.AdminFeedbackResponse;
import app.ouvira.api.dto.AdminMetricsResponse;
import app.ouvira.api.dto.AdminWaitlistResponse;
import app.ouvira.api.dto.InviteBatchRequest;
import app.ouvira.api.dto.InviteBatchResponse;
import app.ouvira.api.dto.InviteEmailRequest;
import app.ouvira.api.dto.InviteQueueResponse;
import app.ouvira.api.dto.InviteResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.model.Invite;
import app.ouvira.api.service.AdminMetricsService;
import app.ouvira.api.service.AdminWaitlistService;
import app.ouvira.api.service.FeedbackService;
import app.ouvira.api.service.InviteService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Rotas de admin. O acesso (papel ADMIN via {@code ADMIN_EMAILS}) é conferido no {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final InviteService invites;
    private final FeedbackService feedback;
    private final AdminMetricsService metrics;
    private final AdminWaitlistService waitlist;

    public AdminController(InviteService invites, FeedbackService feedback, AdminMetricsService metrics,
                           AdminWaitlistService waitlist) {
        this.invites = invites;
        this.feedback = feedback;
        this.metrics = metrics;
        this.waitlist = waitlist;
    }

    @PostMapping("/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public InviteBatchResponse invite(@Valid @RequestBody InviteBatchRequest request) {
        return new InviteBatchResponse(invites.inviteNext(request.count()));
    }

    @PostMapping("/invites/email")
    @ResponseStatus(HttpStatus.CREATED)
    public InviteResponse inviteEmail(@Valid @RequestBody InviteEmailRequest request) {
        return invites.inviteEmail(request.email());
    }

    @GetMapping("/invites/queue")
    public InviteQueueResponse queue() {
        return new InviteQueueResponse(invites.countToInvite());
    }

    @GetMapping("/invites")
    public List<InviteResponse> list(@RequestParam(value = "status", required = false) String status) {
        return invites.list(parseStatus(status));
    }

    @PostMapping("/invites/{id}/resend")
    public InviteResponse resend(@PathVariable long id) {
        return invites.resend(id);
    }

    @PostMapping("/invites/{id}/revoke")
    public InviteResponse revoke(@PathVariable long id) {
        return invites.revoke(id);
    }

    @GetMapping("/feedback")
    public List<AdminFeedbackResponse> feedback(@RequestParam(value = "limit", required = false) Integer limit) {
        return feedback.latest(limit);
    }

    @GetMapping("/metrics")
    public AdminMetricsResponse metrics(@RequestParam(value = "days", required = false) Integer days) {
        return metrics.metrics(days);
    }

    /** A lista de espera, mais recentes primeiro (limit padrão 50, máximo 200). */
    @GetMapping("/waitlist")
    public AdminWaitlistResponse waitlist(@RequestParam(value = "limit", required = false) Integer limit,
                                          @RequestParam(value = "offset", required = false) Integer offset) {
        return waitlist.page(limit, offset);
    }

    private static Invite.Status parseStatus(String status) {
        if (status == null || status.isBlank()) return null;
        try {
            return Invite.Status.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Status inválido. Use PENDING, USED, EXPIRED ou REVOKED.");
        }
    }
}
