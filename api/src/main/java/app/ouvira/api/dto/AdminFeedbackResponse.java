package app.ouvira.api.dto;

import app.ouvira.api.model.Feedback;
import java.time.Instant;

public record AdminFeedbackResponse(long id, long userId, String userEmail, String text, Integer rating,
                                    Long meetingId, String context, Instant createdAt) {
    public static AdminFeedbackResponse of(Feedback f, String email) {
        return new AdminFeedbackResponse(f.getId(), f.getUserId(), email, f.getText(), f.getRating(),
                f.getMeetingId(), f.getContext(), f.getCreatedAt());
    }
}
