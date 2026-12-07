package app.ouvira.api.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Licença de uma assinatura de equipe entregue a um membro. */
@Entity
@Table(name = "seat_assignment")
@IdClass(SeatAssignment.Key.class)
public class SeatAssignment {

    public record Key(Long teamId, Long userId) implements Serializable {}

    @Id
    @Column(name = "team_id")
    private Long teamId;

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "assigned_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime assignedAt;

    protected SeatAssignment() {}

    public SeatAssignment(Long teamId, Long userId) {
        this.teamId = teamId;
        this.userId = userId;
    }

    public Long getTeamId() { return teamId; }
    public Long getUserId() { return userId; }
}
