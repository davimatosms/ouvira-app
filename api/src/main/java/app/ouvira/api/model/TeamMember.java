package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "team_member")
public class TeamMember {

    public static final String DONO = "dono";
    public static final String MEMBRO = "membro";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false, updatable = false)
    private Long teamId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false)
    private String role;

    @Column(name = "joined_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime joinedAt;

    protected TeamMember() {}

    public TeamMember(Long teamId, Long userId, String role) {
        this.teamId = teamId;
        this.userId = userId;
        this.role = role;
    }

    public Long getId() { return id; }
    public Long getTeamId() { return teamId; }
    public Long getUserId() { return userId; }
    public String getRole() { return role; }
    public OffsetDateTime getJoinedAt() { return joinedAt; }
    public boolean isOwner() { return DONO.equals(role); }
}
