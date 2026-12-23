package app.ouvira.api.service;

import app.ouvira.api.dto.AdminFeedbackResponse;
import app.ouvira.api.dto.FeedbackPromptResponse;
import app.ouvira.api.dto.FeedbackRequest;
import app.ouvira.api.dto.FeedbackResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Feedback;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.FeedbackRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeedbackService {

    static final int DEFAULT_LIMIT = 100;
    static final int MAX_LIMIT = 500;

    private final FeedbackRepository feedback;
    private final MeetingRepository meetings;
    private final AppUserRepository users;
    private final PublicIds ids;
    private final Clock clock;

    public FeedbackService(FeedbackRepository feedback, MeetingRepository meetings, AppUserRepository users,
                           PublicIds ids, Clock clock) {
        this.feedback = feedback;
        this.meetings = meetings;
        this.users = users;
        this.ids = ids;
        this.clock = clock;
    }

    @Transactional
    public FeedbackResponse create(long userId, FeedbackRequest req) {
        Long meetingId = req.meetingId() == null || req.meetingId().isBlank() ? null : ids.meeting(req.meetingId());
        java.util.UUID meetingPublicId = meetingId == null ? null : meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada.")).getPublicId();
        String context = req.context() == null || req.context().isBlank() ? null : req.context().trim();
        String text = req.text() == null || req.text().isBlank() ? null : req.text().trim();
        Feedback saved = feedback.save(new Feedback(userId, meetingId, text, req.rating(), context,
                clock.instant()));
        return FeedbackResponse.of(saved, meetingPublicId);
    }

    /**
     * Pede para abrir a pergunta sozinha. Só diz sim uma vez por pessoa, e nunca a quem já mandou feedback.
     * A marca é gravada antes de a tela abrir: se a resposta se perder, a pergunta não aparece, em vez de repetir.
     */
    @Transactional
    public FeedbackPromptResponse claimPrompt(long userId) {
        boolean first = users.claimFeedbackPrompt(userId, clock.instant()) == 1;
        return new FeedbackPromptResponse(first && !feedback.existsByUserId(userId));
    }

    public List<AdminFeedbackResponse> latest(Integer limit) {
        int n = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limit, MAX_LIMIT));
        return feedback.latestWithEmail(PageRequest.of(0, n)).stream()
                .map(row -> AdminFeedbackResponse.of((Feedback) row[0], (String) row[1]))
                .toList();
    }

    /** Os feedbacks enviados pela própria pessoa (exportação de dados). */
    public List<FeedbackResponse> mine(long userId) {
        return feedback.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(f -> FeedbackResponse.of(f, null))
                .toList();
    }
}
