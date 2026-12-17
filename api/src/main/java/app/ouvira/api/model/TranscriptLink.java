package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Link público só com a transcrição, enviado a quem participou (#317). Um por reunião; some com a reunião. */
@Entity
@Table(name = "transcript_link")
public class TranscriptLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false, unique = true)
    private Long meetingId;

    @Column(nullable = false, unique = true, updatable = false)
    private String token;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected TranscriptLink() {}

    public TranscriptLink(Long meetingId, String token) {
        this.meetingId = meetingId;
        this.token = token;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getToken() { return token; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
