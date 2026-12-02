package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Link público de uma reunião. No máximo um por reunião; some junto com a reunião (ON DELETE CASCADE). */
@Entity
@Table(name = "share_link")
public class ShareLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false)
    private Long meetingId;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "include_transcript", nullable = false)
    private boolean includeTranscript;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected ShareLink() {}

    public ShareLink(Long meetingId, String token, OffsetDateTime expiresAt, boolean includeTranscript) {
        this.meetingId = meetingId;
        this.token = token;
        this.expiresAt = expiresAt;
        this.includeTranscript = includeTranscript;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getToken() { return token; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public boolean isIncludeTranscript() { return includeTranscript; }
    public OffsetDateTime getCreatedAt() { return createdAt; }

    public boolean isExpired(OffsetDateTime now) {
        return expiresAt != null && !now.isBefore(expiresAt);
    }
}
