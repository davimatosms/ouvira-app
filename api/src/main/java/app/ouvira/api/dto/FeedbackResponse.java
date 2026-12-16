package app.ouvira.api.dto;

import app.ouvira.api.model.Feedback;
import java.time.Instant;

/** {@code meetingId} é o id público (UUID) da reunião (#161), nunca a chave interna. */
public record FeedbackResponse(long id, String text, Integer rating, java.util.UUID meetingId, String context, Instant createdAt) {
    public static FeedbackResponse of(Feedback f, java.util.UUID meetingPublicId) {
        return new FeedbackResponse(f.getId(), f.getText(), f.getRating(), meetingPublicId, f.getContext(), f.getCreatedAt());
    }
}
