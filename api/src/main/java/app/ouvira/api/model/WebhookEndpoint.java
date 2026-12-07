package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

/** Endpoint de webhook de uma pessoa. O segredo fica cifrado; {@code events} é uma lista separada por vírgula. */
@Entity
@Table(name = "webhook_endpoint")
public class WebhookEndpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(nullable = false)
    private String url;

    @Column(name = "secret_enc", nullable = false)
    private String secretEnc;

    @Column(nullable = false)
    private String events;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "disabled_reason")
    private String disabledReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected WebhookEndpoint() {}

    public WebhookEndpoint(Long ownerId, String url, String secretEnc, List<String> events) {
        this.ownerId = ownerId;
        this.url = url;
        this.secretEnc = secretEnc;
        setEventList(events);
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getSecretEnc() { return secretEnc; }
    public List<String> getEventList() { return events.isBlank() ? List.of() : Arrays.asList(events.split(",")); }
    public void setEventList(List<String> list) { this.events = String.join(",", list); }
    public boolean isActive() { return active; }
    public int getFailureCount() { return failureCount; }
    public void setFailureCount(int failureCount) { this.failureCount = failureCount; }
    public String getDisabledReason() { return disabledReason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }

    public void enable() {
        this.active = true;
        this.failureCount = 0;
        this.disabledReason = null;
    }

    public void disable(String reason) {
        this.active = false;
        this.disabledReason = reason;
    }

    public boolean subscribesTo(String event) { return getEventList().contains(event); }
}
