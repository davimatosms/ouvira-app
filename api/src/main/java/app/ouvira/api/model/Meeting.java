package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "meeting")
public class Meeting {

    public static final String QUEUED = "QUEUED";
    public static final String PROCESSING = "PROCESSING";
    public static final String DONE = "DONE";
    public static final String FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    private String title;

    @Column(nullable = false)
    private String source = "upload";

    @Column(nullable = false)
    private String type = "geral";

    @Column(name = "duration_s")
    private Integer durationS;

    @Column(nullable = false)
    private String status = QUEUED;

    @Column(nullable = false)
    private String language = "pt";

    private String step;

    @Column(nullable = false)
    private int progress;

    private String error;

    @Enumerated(EnumType.STRING)
    @Column(name = "error_code")
    private MeetingErrorCode errorCode;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Meeting() {}

    public Meeting(Long ownerId, String title, String type, String source) {
        this.ownerId = ownerId;
        this.title = title;
        this.type = type;
        this.source = source;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSource() { return source; }
    public String getType() { return type; }
    public Integer getDurationS() { return durationS; }
    public void setDurationS(Integer durationS) { this.durationS = durationS; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getLanguage() { return language; }
    public String getStep() { return step; }
    public void setStep(String step) { this.step = step; }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    public MeetingErrorCode getErrorCode() { return errorCode; }
    public void setErrorCode(MeetingErrorCode errorCode) { this.errorCode = errorCode; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
