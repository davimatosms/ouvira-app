package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "calendar_connection")
public class CalendarConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private CalendarType provider;

    @Column(name = "account_email")
    private String accountEmail;

    @Column(name = "access_token_enc", nullable = false)
    private String accessTokenEnc;

    @Column(name = "refresh_token_enc")
    private String refreshTokenEnc;

    @Column(name = "token_expires_at")
    private OffsetDateTime tokenExpiresAt;

    private String scopes;

    @Column(name = "sync_token", columnDefinition = "text")
    private String syncToken;

    @Column(name = "watch_id")
    private String watchId;

    @Column(name = "watch_resource_id")
    private String watchResourceId;

    @Column(name = "watch_expires_at")
    private OffsetDateTime watchExpiresAt;

    @Column(name = "last_synced_at")
    private OffsetDateTime lastSyncedAt;

    /** Até onde a última leitura completa da agenda foi. */
    @Column(name = "synced_until")
    private OffsetDateTime syncedUntil;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected CalendarConnection() {}

    public CalendarConnection(Long ownerId, CalendarType provider) {
        this.ownerId = ownerId;
        this.provider = provider;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public CalendarType getProvider() { return provider; }
    public String getAccountEmail() { return accountEmail; }
    public String getAccessTokenEnc() { return accessTokenEnc; }
    public String getRefreshTokenEnc() { return refreshTokenEnc; }
    public OffsetDateTime getTokenExpiresAt() { return tokenExpiresAt; }
    public String getScopes() { return scopes; }
    public String getSyncToken() { return syncToken; }
    public void setSyncToken(String syncToken) { this.syncToken = syncToken; }
    public String getWatchId() { return watchId; }
    public String getWatchResourceId() { return watchResourceId; }
    public OffsetDateTime getWatchExpiresAt() { return watchExpiresAt; }
    public OffsetDateTime getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(OffsetDateTime at) { this.lastSyncedAt = at; }
    public OffsetDateTime getSyncedUntil() { return syncedUntil; }
    public void setSyncedUntil(OffsetDateTime until) { this.syncedUntil = until; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public OffsetDateTime getCreatedAt() { return createdAt; }

    public void setTokens(String accessEnc, String refreshEnc, OffsetDateTime expiresAt, String scopes, String accountEmail) {
        this.accessTokenEnc = accessEnc;
        if (refreshEnc != null) this.refreshTokenEnc = refreshEnc;
        this.tokenExpiresAt = expiresAt;
        if (scopes != null) this.scopes = scopes;
        if (accountEmail != null) this.accountEmail = accountEmail;
    }

    public void setWatch(String watchId, String resourceId, OffsetDateTime expiresAt) {
        this.watchId = watchId;
        this.watchResourceId = resourceId;
        this.watchExpiresAt = expiresAt;
    }
}
