package app.ouvira.api.repository;

import app.ouvira.api.model.ParticipantEmailLog;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipantEmailLogRepository extends JpaRepository<ParticipantEmailLog, ParticipantEmailLog.Key> {

    long countBySentAtAfter(OffsetDateTime since);

    long countByIdMeetingId(Long meetingId);

    /** Envios manuais (reunião sem robô, #503) de uma pessoa, somando todas as reuniões dela. */
    @Query("""
            select count(l) from ParticipantEmailLog l, Meeting m
            where m.id = l.id.meetingId and m.ownerId = :ownerId and l.sentAt >= :since
              and not exists (select 1 from BotSession b where b.meetingId = m.id)""")
    long countManualByOwnerSince(@Param("ownerId") Long ownerId, @Param("since") OffsetDateTime since);
}
