package app.ouvira.api.repository;

import app.ouvira.api.model.Speaker;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SpeakerRepository extends JpaRepository<Speaker, Long> {

    List<Speaker> findByMeetingIdOrderByIdAsc(Long meetingId);

    List<Speaker> findByMeetingIdInOrderByIdAsc(Collection<Long> meetingIds);

    @Transactional
    @Modifying
    @Query("delete from Speaker s where s.meetingId = :meetingId")
    void deleteAllByMeeting(@Param("meetingId") Long meetingId);
}
