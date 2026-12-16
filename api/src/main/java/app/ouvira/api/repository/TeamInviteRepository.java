package app.ouvira.api.repository;

import app.ouvira.api.model.TeamInvite;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamInviteRepository extends JpaRepository<TeamInvite, Long> {

    List<TeamInvite> findByTeamIdAndStatusOrderByIdDesc(Long teamId, String status);

    List<TeamInvite> findByEmailAndStatusOrderByIdDesc(String email, String status);

    Optional<TeamInvite> findByIdAndTeamId(Long id, Long teamId);

    boolean existsByTeamIdAndEmailAndStatus(Long teamId, String email, String status);

    /** Chave interna pelo id público (#161). */
    @Query("select i.id from TeamInvite i where i.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") java.util.UUID publicId);

    /** Apaga os convites recusados respondidos antes de {@code before}. Pendentes e aceitos ficam. */
    @Modifying
    @Query(value = "DELETE FROM team_invite WHERE status = 'recusado' AND responded_at < :before", nativeQuery = true)
    int deleteDeclinedBefore(@Param("before") Instant before);
}
