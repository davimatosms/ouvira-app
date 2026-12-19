package app.ouvira.api.repository;

import app.ouvira.api.model.Segment;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SegmentRepository extends JpaRepository<Segment, Long> {

    List<Segment> findByMeetingIdOrderByStartMsAsc(Long meetingId);

    /** Passa as falas de um falante para outro da mesma reunião (#444: dois falantes que são a mesma pessoa). */
    @Transactional
    @Modifying
    @Query("update Segment s set s.speakerId = :to where s.meetingId = :meetingId and s.speakerId = :from")
    int moveSpeaker(@Param("meetingId") Long meetingId, @Param("from") Long from, @Param("to") Long to);

    @Transactional
    @Modifying
    @Query("delete from Segment s where s.meetingId = :meetingId")
    void deleteAllByMeeting(@Param("meetingId") Long meetingId);

    /** Trechos de transcrição que contêm {@code q}, só de reuniões legíveis por {@code userId}; {@code meetingId} 0 = todas. */
    @Query("""
            select s from Segment s
            where lower(s.text) like lower(concat('%', :q, '%'))
              and (:meetingId = 0 or s.meetingId = :meetingId)
              and s.meetingId in (select m.id from Meeting m
                                  where m.ownerId = :userId
                                     or exists (select 1 from MeetingTeam mt, TeamMember tm
                                                where mt.meetingId = m.id and tm.teamId = mt.teamId and tm.userId = :userId))
            order by s.meetingId desc, s.startMs asc
            """)
    List<Segment> searchReadable(@Param("userId") Long userId, @Param("q") String q,
                                 @Param("meetingId") Long meetingId, Pageable page);

    /** Trechos que contêm o padrão {@code p} (de {@link MeetingRepository#contains}) nas reuniões dadas (#244). */
    @Query("""
            select s from Segment s
            where s.meetingId in :meetingIds and lower(s.text) like lower(:p) escape '!'
            order by s.meetingId, s.startMs
            """)
    List<Segment> findMatching(@Param("meetingIds") java.util.Collection<Long> meetingIds, @Param("p") String p);
}
