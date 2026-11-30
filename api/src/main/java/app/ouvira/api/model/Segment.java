package app.ouvira.api.model;

import jakarta.persistence.*;

@Entity
@Table(name = "segment")
public class Segment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false)
    private Long meetingId;

    @Column(name = "speaker_id")
    private Long speakerId;

    @Column(name = "start_ms", nullable = false)
    private int startMs;

    @Column(name = "end_ms", nullable = false)
    private int endMs;

    @Column(nullable = false)
    private String text;

    protected Segment() {}

    public Segment(Long meetingId, Long speakerId, int startMs, int endMs, String text) {
        this.meetingId = meetingId;
        this.speakerId = speakerId;
        this.startMs = startMs;
        this.endMs = endMs;
        this.text = text;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public Long getSpeakerId() { return speakerId; }
    public int getStartMs() { return startMs; }
    public int getEndMs() { return endMs; }
    public String getText() { return text; }
}
