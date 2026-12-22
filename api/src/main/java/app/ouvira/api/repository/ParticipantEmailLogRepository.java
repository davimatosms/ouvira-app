package app.ouvira.api.repository;

import app.ouvira.api.model.ParticipantEmailLog;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipantEmailLogRepository extends JpaRepository<ParticipantEmailLog, ParticipantEmailLog.Key> {

    long countBySentAtAfter(OffsetDateTime since);

    long countByIdMeetingId(Long meetingId);
}
