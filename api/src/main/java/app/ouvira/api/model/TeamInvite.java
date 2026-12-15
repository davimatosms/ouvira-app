package app.ouvira.api.model;

import java.util.UUID;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Convite por e-mail para uma equipe. O e-mail é guardado em minúsculas. */
@Entity
@Table(name = "team_invite")
public class TeamInvite {

    public static final String PENDENTE = "pendente";
    public static final String ACEITO = "aceito";
    public static final String RECUSADO = "recusado";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id que sai na API (#161): aleatório, para não revelar quantos registros existem. A chave interna segue {@code id}. */
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "team_id", nullable = false, updatable = false)
    private Long teamId;

    @Column(nullable = false, updatable = false)
    private String email;

    @Column(name = "invited_by", nullable = false, updatable = false)
    private Long invitedBy;

    @Column(nullable = false)
    private String status = PENDENTE;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "responded_at")
    private OffsetDateTime respondedAt;

    protected TeamInvite() {}

    public TeamInvite(Long teamId, String email, Long invitedBy) {
        this.teamId = teamId;
        this.email = email;
        this.invitedBy = invitedBy;
    }

    public UUID getPublicId() { return publicId; }

    public Long getId() { return id; }
    public Long getTeamId() { return teamId; }
    public String getEmail() { return email; }
    public Long getInvitedBy() { return invitedBy; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getRespondedAt() { return respondedAt; }
    public boolean isPending() { return PENDENTE.equals(status); }

    public void respond(String newStatus, OffsetDateTime at) {
        this.status = newStatus;
        this.respondedAt = at;
    }
}
