package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "job")
public class Job {

    public static final String QUEUED = "QUEUED";
    public static final String PROCESSING = "PROCESSING";
    public static final String DONE = "DONE";
    public static final String FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false)
    private Long meetingId;

    @Column(nullable = false)
    private String step = "PREPARE";

    @Column(nullable = false)
    private String status = QUEUED;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "audio_path")
    private String audioPath;

    private String error;

    @Column(name = "locked_at")
    private OffsetDateTime lockedAt;

    @Column(name = "run_after", nullable = false)
    private OffsetDateTime runAfter = OffsetDateTime.now();

    @Column(name = "audio_seconds")
    private Integer audioSeconds;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected Job() {}

    public Job(Long meetingId, String audioPath) {
        this.meetingId = meetingId;
        this.audioPath = audioPath;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getStep() { return step; }
    public void setStep(String step) { this.step = step; touch(); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; touch(); }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public String getAudioPath() { return audioPath; }
    public void setAudioPath(String audioPath) { this.audioPath = audioPath; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    public OffsetDateTime getLockedAt() { return lockedAt; }
    public void setLockedAt(OffsetDateTime lockedAt) { this.lockedAt = lockedAt; }
    public OffsetDateTime getRunAfter() { return runAfter; }
    public void setRunAfter(OffsetDateTime runAfter) { this.runAfter = runAfter; }

    public Integer getAudioSeconds() { return audioSeconds; }
    public void setAudioSeconds(Integer audioSeconds) { this.audioSeconds = audioSeconds; }

    private void touch() { this.updatedAt = OffsetDateTime.now(); }
}
