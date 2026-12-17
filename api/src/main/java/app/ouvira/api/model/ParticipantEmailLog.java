package app.ouvira.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Uma transcrição enviada a um participante (#317). Só o hash do e-mail. */
@Entity
@Table(name = "participant_email_log")
public class ParticipantEmailLog {

    @Embeddable
    public record Key(@Column(name = "meeting_id") Long meetingId, @Column(name = "email_hash") String emailHash)
            implements Serializable {}

    @EmbeddedId
    private Key id;

    @Column(name = "sent_at", insertable = false, updatable = false)
    private OffsetDateTime sentAt;

    protected ParticipantEmailLog() {
    }

    public ParticipantEmailLog(long meetingId, String emailHash) {
        this.id = new Key(meetingId, emailHash);
    }

    public Key getId() {
        return id;
    }
}
