package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Token pessoal do servidor MCP. Só o hash do token é guardado. */
@Entity
@Table(name = "mcp_token")
public class McpToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(nullable = false)
    private String name;

    @Column(name = "token_hash", nullable = false, updatable = false)
    private String tokenHash;

    @Column(nullable = false, updatable = false)
    private String prefix;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "last_used_at")
    private OffsetDateTime lastUsedAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    protected McpToken() {}

    public McpToken(Long ownerId, String name, String tokenHash, String prefix) {
        this.ownerId = ownerId;
        this.name = name;
        this.tokenHash = tokenHash;
        this.prefix = prefix;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getTokenHash() { return tokenHash; }
    public String getPrefix() { return prefix; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(OffsetDateTime lastUsedAt) { this.lastUsedAt = lastUsedAt; }
    public OffsetDateTime getRevokedAt() { return revokedAt; }
    public void revoke() { this.revokedAt = OffsetDateTime.now(); }
    public boolean isRevoked() { return revokedAt != null; }
}
