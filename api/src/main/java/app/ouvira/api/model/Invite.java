package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Convite do beta fechado: uso único, com validade. Só o hash do código fica no banco. */
@Entity
@Table(name = "invite")
public class Invite {

    public enum Status { PENDING, USED, EXPIRED, REVOKED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "waitlist_id")
    private Long waitlistId;

    @Column(nullable = false)
    private String email;

    @Column(name = "code_hash", nullable = false, unique = true)
    private String codeHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "used_by_email")
    private String usedByEmail;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected Invite() {}

    public Invite(Long waitlistId, String email, String codeHash, Instant createdAt, Instant expiresAt) {
        this.createdAt = createdAt;
        this.waitlistId = waitlistId;
        this.email = email;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    public Status status(Instant now) {
        if (usedAt != null) return Status.USED;
        if (revokedAt != null) return Status.REVOKED;
        if (!now.isBefore(expiresAt)) return Status.EXPIRED;
        return Status.PENDING;
    }

    public Long getId() { return id; }
    public Long getWaitlistId() { return waitlistId; }
    public String getEmail() { return email; }
    public String getCodeHash() { return codeHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getSentAt() { return sentAt; }
    public Instant getUsedAt() { return usedAt; }
    public String getUsedByEmail() { return usedByEmail; }
    public Instant getRevokedAt() { return revokedAt; }

    public void renew(String codeHash, Instant expiresAt) {
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.sentAt = null;
    }

    public void markSent(Instant at) { this.sentAt = at; }
    public void revoke(Instant at) { if (revokedAt == null) revokedAt = at; }
}
