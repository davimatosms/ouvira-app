package app.ouvira.api.model;

import java.util.UUID;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Pasta de equipe (workspace). */
@Entity
@Table(name = "team")
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id que sai na API (#161): aleatório, para não revelar quantos registros existem. A chave interna segue {@code id}. */
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    @Column(nullable = false)
    private String name;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Team() {}

    public Team(String name, Long ownerId) {
        this.name = name;
        this.ownerId = ownerId;
    }

    public UUID getPublicId() { return publicId; }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getOwnerId() { return ownerId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
