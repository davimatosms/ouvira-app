package app.ouvira.api.repository;

import app.ouvira.api.model.Segment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SegmentRepository extends JpaRepository<Segment, Long> {

    List<Segment> findByMeetingIdOrderByStartMsAsc(Long meetingId);

    @Transactional
    @Modifying
    @Query("delete from Segment s where s.meetingId = :meetingId")
    void deleteAllByMeeting(@Param("meetingId") Long meetingId);
}
