package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Reunião compartilhada com uma equipe (leitura de transcrição, resumo e tarefas; nunca o áudio). */
@Entity
@Table(name = "meeting_team")
public class MeetingTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false)
    private Long meetingId;

    @Column(name = "team_id", nullable = false, updatable = false)
    private Long teamId;

    @Column(name = "shared_by", nullable = false, updatable = false)
    private Long sharedBy;

    @Column(name = "shared_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime sharedAt;

    protected MeetingTeam() {}

    public MeetingTeam(Long meetingId, Long teamId, Long sharedBy) {
        this.meetingId = meetingId;
        this.teamId = teamId;
        this.sharedBy = sharedBy;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public Long getTeamId() { return teamId; }
    public Long getSharedBy() { return sharedBy; }
    public OffsetDateTime getSharedAt() { return sharedAt; }
}
