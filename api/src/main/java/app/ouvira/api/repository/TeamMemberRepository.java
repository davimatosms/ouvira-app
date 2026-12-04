package app.ouvira.api.repository;

import app.ouvira.api.model.TeamMember;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

    Optional<TeamMember> findByTeamIdAndUserId(Long teamId, Long userId);

    List<TeamMember> findByTeamIdOrderByIdAsc(Long teamId);

    List<TeamMember> findByUserId(Long userId);

    List<TeamMember> findByTeamIdIn(Collection<Long> teamIds);
}
