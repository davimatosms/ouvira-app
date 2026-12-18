package app.ouvira.api.model;

import java.util.UUID;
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

    /** Id que sai na API (#161): aleatório, para não revelar quantos registros existem. A chave interna segue {@code id}. */
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    /** Quem o Meet mostrou falando, enviado pela extensão (#470): lista JSON de {@link app.ouvira.api.service.MeetSpeakers.Turn}. */
    @Column(name = "speakers_json")
    private String speakersJson;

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

    @Column(name = "audio_path")
    private String audioPath;

    @Column(name = "audio_size_bytes")
    private Long audioSizeBytes;

    @Column(name = "audio_content_type")
    private String audioContentType;

    @Column(name = "audio_expires_at")
    private OffsetDateTime audioExpiresAt;

    /** Marca de revogação do aceite de treino: a reunião não pode entrar em conjunto de treino. */
    @Column(name = "training_excluded_at")
    private OffsetDateTime trainingExcludedAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Meeting() {}

    public Meeting(Long ownerId, String title, String type, String source) {
        this.ownerId = ownerId;
        this.title = title;
        this.type = type;
        this.source = source;
    }

    public UUID getPublicId() { return publicId; }
    public String getSpeakersJson() { return speakersJson; }
    public void setSpeakersJson(String speakersJson) { this.speakersJson = speakersJson; }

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
    public String getAudioPath() { return audioPath; }
    public Long getAudioSizeBytes() { return audioSizeBytes; }
    public String getAudioContentType() { return audioContentType; }
    public OffsetDateTime getAudioExpiresAt() { return audioExpiresAt; }
    public void setAudioExpiresAt(OffsetDateTime at) { this.audioExpiresAt = at; }
    public OffsetDateTime getTrainingExcludedAt() { return trainingExcludedAt; }
    public void setTrainingExcludedAt(OffsetDateTime at) { this.trainingExcludedAt = at; }

    public void attachAudio(String path, long sizeBytes, String contentType, OffsetDateTime expiresAt) {
        this.audioPath = path;
        this.audioSizeBytes = sizeBytes;
        this.audioContentType = contentType;
        this.audioExpiresAt = expiresAt;
    }

    public void clearAudio() {
        this.audioPath = null;
        this.audioSizeBytes = null;
        this.audioContentType = null;
        this.audioExpiresAt = null;
    }

    /** Tem áudio guardado e dentro do prazo (o job diário apaga o arquivo depois que vence). */
    public boolean hasAudio(OffsetDateTime now) {
        return audioPath != null && (audioExpiresAt == null || audioExpiresAt.isAfter(now));
    }
}
