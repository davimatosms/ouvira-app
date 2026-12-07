package app.ouvira.api.repository;

import app.ouvira.api.model.SeatAssignment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

public interface SeatAssignmentRepository extends JpaRepository<SeatAssignment, SeatAssignment.Key> {

    List<SeatAssignment> findByTeamId(Long teamId);

    long countByTeamId(Long teamId);

    boolean existsByTeamIdAndUserId(Long teamId, Long userId);

    @Transactional
    void deleteByTeamIdAndUserId(Long teamId, Long userId);
}
