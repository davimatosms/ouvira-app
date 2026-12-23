package app.ouvira.api.controller;

import java.util.List;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.FeedbackPromptResponse;
import app.ouvira.api.dto.FeedbackRequest;
import app.ouvira.api.dto.FeedbackResponse;
import app.ouvira.api.service.FeedbackService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final FeedbackService feedback;

    public FeedbackController(FeedbackService feedback) {
        this.feedback = feedback;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody FeedbackRequest request) {
        return feedback.create(user.id(), request);
    }

    /** Os feedbacks da própria pessoa, para "Exportar meus dados". {@code meetingId} não vem. */
    @GetMapping
    public List<FeedbackResponse> mine(@AuthenticationPrincipal AuthUser user) {
        return feedback.mine(user.id());
    }

    /** Reserva a única abertura automática da pergunta de feedback. */
    @PostMapping("/prompt")
    public FeedbackPromptResponse claimPrompt(@AuthenticationPrincipal AuthUser user) {
        return feedback.claimPrompt(user.id());
    }
}
