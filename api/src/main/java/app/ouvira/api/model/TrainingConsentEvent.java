package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Histórico (prova) de cada aceite ou revogação do uso para treino de IA. */
@Entity
@Table(name = "training_consent_event")
public class TrainingConsentEvent {

    public static final String ACCEPTED = "ACCEPTED";
    public static final String REVOKED = "REVOKED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false, updatable = false)
    private String action;

    @Column(nullable = false, updatable = false)
    private String version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TrainingConsentEvent() {}

    public TrainingConsentEvent(Long userId, String action, String version, Instant createdAt) {
        this.userId = userId;
        this.action = action;
        this.version = version;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getAction() { return action; }
    public String getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
}
