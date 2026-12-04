package app.ouvira.api.repository;

import app.ouvira.api.model.TeamInvite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamInviteRepository extends JpaRepository<TeamInvite, Long> {

    List<TeamInvite> findByTeamIdAndStatusOrderByIdDesc(Long teamId, String status);

    List<TeamInvite> findByEmailAndStatusOrderByIdDesc(String email, String status);

    Optional<TeamInvite> findByIdAndTeamId(Long id, Long teamId);

    boolean existsByTeamIdAndEmailAndStatus(Long teamId, String email, String status);
}
