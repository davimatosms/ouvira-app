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

    protected WaitlistEntry() {}

    public WaitlistEntry(String email, String confirmToken, String source) {
        this.email = email;
        this.confirmToken = confirmToken;
        this.source = source;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getConfirmedAt() { return confirmedAt; }
    public String getConfirmToken() { return confirmToken; }
    public String getSource() { return source; }

    public boolean isConfirmed() { return confirmedAt != null; }

    public void confirm() {
        if (confirmedAt == null) confirmedAt = OffsetDateTime.now();
    }
}
