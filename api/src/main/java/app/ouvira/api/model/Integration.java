package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "integration")
public class Integration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private IntegrationType type;

    @Column(name = "access_token_enc", nullable = false)
    private String accessTokenEnc;

    @Column(name = "account_name")
    private String accountName;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Integration() {}

    public Integration(Long ownerId, IntegrationType type, String accessTokenEnc, String accountName) {
        this.ownerId = ownerId;
        this.type = type;
        this.accessTokenEnc = accessTokenEnc;
        this.accountName = accountName;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public IntegrationType getType() { return type; }
    public String getAccessTokenEnc() { return accessTokenEnc; }
    public String getAccountName() { return accountName; }
    public OffsetDateTime getCreatedAt() { return createdAt; }

    public void replaceToken(String accessTokenEnc, String accountName) {
        this.accessTokenEnc = accessTokenEnc;
        this.accountName = accountName;
    }
}
