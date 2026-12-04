package app.ouvira.api.repository;

import app.ouvira.api.model.MeetingTeam;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface MeetingTeamRepository extends JpaRepository<MeetingTeam, Long> {

    Optional<MeetingTeam> findByMeetingIdAndTeamId(Long meetingId, Long teamId);

    List<MeetingTeam> findByMeetingId(Long meetingId);

    /** Quem sai da equipe leva junto o que compartilhou com ela. */
    @Transactional
    @Modifying
    @Query("delete from MeetingTeam mt where mt.teamId = :teamId and mt.sharedBy = :userId")
    void deleteSharedBy(@Param("teamId") Long teamId, @Param("userId") Long userId);
}
