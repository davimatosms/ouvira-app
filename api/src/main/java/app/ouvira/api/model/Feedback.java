package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "feedback")
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "meeting_id")
    private Long meetingId;

    /** Nulo quando a pessoa só deu a nota. */
    private String text;

    private Integer rating;

    private String context;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Feedback() {}

    public Feedback(Long userId, Long meetingId, String text, Integer rating, String context, Instant createdAt) {
        this.createdAt = createdAt;
        this.userId = userId;
        this.meetingId = meetingId;
        this.text = text;
        this.rating = rating;
        this.context = context;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getMeetingId() { return meetingId; }
    public String getText() { return text; }
    public Integer getRating() { return rating; }
    public String getContext() { return context; }
    public Instant getCreatedAt() { return createdAt; }
}
