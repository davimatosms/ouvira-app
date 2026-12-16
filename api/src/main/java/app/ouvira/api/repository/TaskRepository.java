package app.ouvira.api.repository;

import app.ouvira.api.model.Task;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    /** Chave interna pelo id público (#161). */
    @org.springframework.data.jpa.repository.Query("select t.id from Task t where t.publicId = :publicId")
    java.util.Optional<Long> findIdByPublicId(@org.springframework.data.repository.query.Param("publicId") java.util.UUID publicId);

    List<Task> findByMeetingIdOrderByIdAsc(Long meetingId);

    List<Task> findByMeetingIdInOrderByIdAsc(java.util.Collection<Long> meetingIds);

    @Query("""
            select t from Task t
            where t.meetingId in (select m.id from Meeting m where m.ownerId = :ownerId)
            order by t.id desc
            """)
    List<Task> findAllByOwner(@Param("ownerId") Long ownerId);

    @Query("""
            select t from Task t
            where t.done = :done
              and t.meetingId in (select m.id from Meeting m where m.ownerId = :ownerId)
            order by t.id desc
            """)
    List<Task> findAllByOwnerAndDone(@Param("ownerId") Long ownerId, @Param("done") boolean done);

    @Query("""
            select t from Task t
            where t.meetingId in (select mt.meetingId from MeetingTeam mt where mt.teamId = :teamId)
            order by t.id desc
            """)
    List<Task> findAllByTeam(@Param("teamId") Long teamId);

    @Query("""
            select t from Task t
            where t.done = :done
              and t.meetingId in (select mt.meetingId from MeetingTeam mt where mt.teamId = :teamId)
            order by t.id desc
            """)
    List<Task> findAllByTeamAndDone(@Param("teamId") Long teamId, @Param("done") boolean done);

    @Query("""
            select t from Task t
            where t.id = :id
              and t.meetingId in (select m.id from Meeting m where m.ownerId = :ownerId)
            """)
    Optional<Task> findByIdAndOwner(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Transactional
    @Modifying
    @Query("delete from Task t where t.meetingId = :meetingId")
    void deleteAllByMeeting(@Param("meetingId") Long meetingId);
}
