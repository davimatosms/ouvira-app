package app.ouvira.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Um e-mail descadastrado da transcrição para participantes (#317). Só o hash, nunca o endereço. */
@Entity
@Table(name = "email_suppression")
public class EmailSuppression {

    @Id
    @Column(name = "email_hash")
    private String emailHash;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected EmailSuppression() {
    }

    public EmailSuppression(String emailHash) {
        this.emailHash = emailHash;
    }

    public String getEmailHash() {
        return emailHash;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
