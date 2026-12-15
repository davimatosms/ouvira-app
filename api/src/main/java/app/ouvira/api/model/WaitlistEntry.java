package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "waitlist")
public class WaitlistEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "confirmed_at")
    private OffsetDateTime confirmedAt;

    @Column(name = "confirm_token", nullable = false, unique = true)
    private String confirmToken;

    private String source;

    @Column(name = "utm_medium")
    private String utmMedium;

    @Column(name = "utm_campaign")
    private String utmCampaign;

    /** Só o host do site de onde a pessoa veio (ex.: "tabnews.com.br"). */
    private String referrer;

    protected WaitlistEntry() {}

    public WaitlistEntry(String email, String confirmToken, String source) {
        this(email, confirmToken, source, null, null, null);
    }

    public WaitlistEntry(String email, String confirmToken, String source, String utmMedium, String utmCampaign, String referrer) {
        this.email = email;
        this.confirmToken = confirmToken;
        this.source = source;
        this.utmMedium = utmMedium;
        this.utmCampaign = utmCampaign;
        this.referrer = referrer;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getConfirmedAt() { return confirmedAt; }
    public String getConfirmToken() { return confirmToken; }
    public String getSource() { return source; }
    public String getUtmMedium() { return utmMedium; }
    public String getUtmCampaign() { return utmCampaign; }
    public String getReferrer() { return referrer; }

    public boolean isConfirmed() { return confirmedAt != null; }

    public void confirm() {
        if (confirmedAt == null) confirmedAt = OffsetDateTime.now();
    }
}
