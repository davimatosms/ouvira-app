package app.ouvira.api.model;

import java.util.UUID;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "calendar_event")
public class CalendarEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id que sai na API (#161): aleatório, para não revelar quantos registros existem. A chave interna segue {@code id}. */
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "connection_id", nullable = false, updatable = false)
    private Long connectionId;

    @Column(name = "external_id", nullable = false, updatable = false)
    private String externalId;

    private String title;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Column(name = "meeting_url", nullable = false)
    private String meetingUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeetingPlatform platform;

    @Column(name = "organizer_email")
    private String organizerEmail;

    @Column(name = "organizer_self", nullable = false)
    private boolean organizerSelf;

    @Column(name = "external_guests", nullable = false)
    private boolean externalGuests;

    @Column(name = "attendees_json", nullable = false)
    private String attendeesJson = "[]";

    /** null = vale a regra do usuário; true/false = escolha feita neste evento. */
    @Column(name = "auto_join")
    private Boolean autoJoin;

    /** O e-mail do robô está entre os convidados (#472). */
    private boolean botInvited;

    /** Id da série no fornecedor (#422). null = reunião avulsa. */
    @Column(name = "series_key")
    private String seriesKey;

    /** Escolha feita para a série inteira (cópia de calendar_series_choice). null = sem escolha. */
    @Column(name = "series_auto_join")
    private Boolean seriesAutoJoin;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected CalendarEvent() {}

    public CalendarEvent(Long ownerId, Long connectionId, String externalId) {
        this.ownerId = ownerId;
        this.connectionId = connectionId;
        this.externalId = externalId;
    }

    public void update(String title, OffsetDateTime startsAt, OffsetDateTime endsAt, String meetingUrl, MeetingPlatform platform,
                       String organizerEmail, boolean organizerSelf, boolean externalGuests, String attendeesJson) {
        this.title = title;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.meetingUrl = meetingUrl;
        this.platform = platform;
        this.organizerEmail = organizerEmail;
        this.organizerSelf = organizerSelf;
        this.externalGuests = externalGuests;
        this.attendeesJson = attendeesJson;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getPublicId() { return publicId; }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public Long getConnectionId() { return connectionId; }
    public String getExternalId() { return externalId; }
    public String getTitle() { return title; }
    public OffsetDateTime getStartsAt() { return startsAt; }
    public OffsetDateTime getEndsAt() { return endsAt; }
    public String getMeetingUrl() { return meetingUrl; }
    public MeetingPlatform getPlatform() { return platform; }
    public String getOrganizerEmail() { return organizerEmail; }
    public boolean isOrganizerSelf() { return organizerSelf; }
    public boolean isExternalGuests() { return externalGuests; }
    public String getAttendeesJson() { return attendeesJson; }
    public Boolean getAutoJoin() { return autoJoin; }
    public void setAutoJoin(Boolean autoJoin) { this.autoJoin = autoJoin; }
    public boolean isBotInvited() { return botInvited; }
    public void setBotInvited(boolean botInvited) { this.botInvited = botInvited; }

    public String getSeriesKey() { return seriesKey; }
    public void setSeriesKey(String seriesKey) { this.seriesKey = seriesKey; }
    public Boolean getSeriesAutoJoin() { return seriesAutoJoin; }
    public void setSeriesAutoJoin(Boolean seriesAutoJoin) { this.seriesAutoJoin = seriesAutoJoin; }

    /** Escolha que vale para esta data: a dela vence a da série; null = vale a regra do usuário. */
    public Boolean effectiveChoice() { return autoJoin != null ? autoJoin : seriesAutoJoin; }
}
