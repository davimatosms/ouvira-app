package app.ouvira.api.model;

import java.util.UUID;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "bot_session")
public class BotSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id que sai na API (#161): aleatório, para não revelar quantos registros existem. A chave interna segue {@code id}. */
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "calendar_event_id")
    private Long calendarEventId;

    @Column(name = "meeting_id")
    private Long meetingId;

    /** Outra pessoa do Ouvira que já tem o robô nesta reunião; esta sessão não roda robô, só acompanha. */
    @Column(name = "host_session_id")
    private Long hostSessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeetingPlatform platform;

    @Column(name = "meeting_url", nullable = false)
    private String meetingUrl;

    @Column(name = "meeting_key", nullable = false)
    private String meetingKey;

    private String title;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at")
    private OffsetDateTime endsAt;

    @Column(name = "run_at", nullable = false)
    private OffsetDateTime runAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BotStatus status = BotStatus.AGENDADO;

    @Column(name = "status_timeline", nullable = false)
    private String statusTimeline = "[]";

    private String detail;

    @Column(name = "error_code")
    private String errorCode;

    @Column(nullable = false)
    private boolean manual;

    /** Nomes que o robô viu na reunião, em JSON (lista de textos). null = o robô não informou (#317). */
    @Column(name = "participants_json")
    private String participantsJson;

    /** Quem pode receber a transcrição sem evento da agenda, em JSON ([{email, name, self}]). null = ninguém (#317). */
    @Column(name = "invited_json")
    private String invitedJson;
    /** Quem o Meet mostrou falando, em JSON (lista de {name, startMs, endMs}). null = o robô não informou (#443). */
    @Column(name = "speakers_json")
    private String speakersJson;

    @Column(name = "claimed_at")
    private OffsetDateTime claimedAt;

    @Column(name = "joined_at")
    private OffsetDateTime joinedAt;

    @Column(name = "left_at")
    private OffsetDateTime leftAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected BotSession() {}

    public BotSession(Long ownerId, MeetingPlatform platform, String meetingUrl, String meetingKey, String title,
                      OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime runAt, boolean manual) {
        this.ownerId = ownerId;
        this.platform = platform;
        this.meetingUrl = meetingUrl;
        this.meetingKey = meetingKey;
        this.title = title;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.runAt = runAt;
        this.manual = manual;
    }

    public UUID getPublicId() { return publicId; }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public Long getCalendarEventId() { return calendarEventId; }
    public void setCalendarEventId(Long id) { this.calendarEventId = id; }
    public Long getMeetingId() { return meetingId; }
    public String getParticipantsJson() { return participantsJson; }
    public void setParticipantsJson(String json) { this.participantsJson = json; this.updatedAt = OffsetDateTime.now(); }
    public String getInvitedJson() { return invitedJson; }
    public void setInvitedJson(String json) { this.invitedJson = json; }
    public String getSpeakersJson() { return speakersJson; }
    public void setSpeakersJson(String json) { this.speakersJson = json; this.updatedAt = OffsetDateTime.now(); }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getHostSessionId() { return hostSessionId; }
    public void setHostSessionId(Long id) { this.hostSessionId = id; }
    public MeetingPlatform getPlatform() { return platform; }
    public String getMeetingUrl() { return meetingUrl; }
    public String getMeetingKey() { return meetingKey; }
    public String getTitle() { return title; }
    public OffsetDateTime getStartsAt() { return startsAt; }
    public OffsetDateTime getEndsAt() { return endsAt; }
    public OffsetDateTime getRunAt() { return runAt; }
    public BotStatus getStatus() { return status; }
    public String getStatusTimeline() { return statusTimeline; }
    public String getDetail() { return detail; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public boolean isManual() { return manual; }
    public OffsetDateTime getClaimedAt() { return claimedAt; }
    public OffsetDateTime getJoinedAt() { return joinedAt; }
    public OffsetDateTime getLeftAt() { return leftAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }

    public void reschedule(String title, OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime runAt) {
        this.title = title;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.runAt = runAt;
        this.updatedAt = OffsetDateTime.now();
    }

    /** Muda o status; o JSON da linha do tempo já vem montado pelo serviço. */
    public void moveTo(BotStatus status, String detail, String timelineJson, OffsetDateTime now) {
        this.status = status;
        this.detail = detail;
        this.statusTimeline = timelineJson;
        this.updatedAt = now;
        if (status == BotStatus.GRAVANDO && joinedAt == null) joinedAt = now;
        if (!status.open() && status != BotStatus.PROCESSANDO) leftAt = now;
    }

    public void markClaimed(OffsetDateTime now) {
        this.claimedAt = now;
        this.updatedAt = now;
    }

    /** Sinal de vida do robô. */
    public void heartbeat(OffsetDateTime now) { this.updatedAt = now; }
}
