package app.ouvira.api.model;

import jakarta.persistence.*;

@Entity
@Table(name = "speaker")
public class Speaker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false)
    private Long meetingId;

    @Column(nullable = false, updatable = false)
    private String label;

    @Column(name = "display_name")
    private String displayName;

    protected Speaker() {}

    public Speaker(Long meetingId, String label) {
        this.meetingId = meetingId;
        this.label = label;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getLabel() { return label; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
}
