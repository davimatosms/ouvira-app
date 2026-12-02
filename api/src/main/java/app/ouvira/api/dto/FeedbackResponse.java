package app.ouvira.api.dto;

import app.ouvira.api.model.Feedback;
import java.time.Instant;

public record FeedbackResponse(long id, String text, Integer rating, Long meetingId, String context, Instant createdAt) {
    public static FeedbackResponse of(Feedback f) {
        return new FeedbackResponse(f.getId(), f.getText(), f.getRating(), f.getMeetingId(), f.getContext(), f.getCreatedAt());
    }
}
