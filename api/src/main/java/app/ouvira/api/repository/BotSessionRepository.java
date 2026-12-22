package app.ouvira.api.repository;

import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.BotStatus;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Sessões do robô, que também são a fila de {@code BOT_JOIN}: as consultas com lock precisam de uma transação. */
public interface BotSessionRepository extends JpaRepository<BotSession, Long> {

    /** Chave interna pelo id público (#161). */
    @org.springframework.data.jpa.repository.Query("select x.id from BotSession x where x.publicId = :publicId")
    java.util.Optional<Long> findIdByPublicId(@org.springframework.data.repository.query.Param("publicId") java.util.UUID publicId);


    /** Próxima sessão pronta para o robô entrar. Quem outro worker já travou é pulado. */
    @Query(value = """
            SELECT * FROM bot_session
            WHERE status = 'AGENDADO' AND host_session_id IS NULL AND run_at <= :now
            ORDER BY run_at, id
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<BotSession> lockNextDue(@Param("now") OffsetDateTime now);

    /** Quantos robôs estão ocupando vaga agora (entrando, na sala de espera ou gravando). */
    @Query("select count(s) from BotSession s where s.status in :statuses and s.hostSessionId is null")
    long countByStatusIn(@Param("statuses") Collection<BotStatus> statuses);

    Optional<BotSession> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<BotSession> findFirstByCalendarEventIdAndStatusNot(Long calendarEventId, BotStatus status);

    List<BotSession> findByHostSessionId(Long hostSessionId);

    /** As sessões em que o robô está agora por esta pessoa (quem só acompanha a sala não conta). */
    List<BotSession> findByOwnerIdAndStatusInAndHostSessionIdIsNull(Long ownerId, Collection<BotStatus> statuses);

    List<BotSession> findByOwnerIdOrderByStartsAtDesc(Long ownerId, Pageable pageable);

    List<BotSession> findByMeetingId(Long meetingId);

    /** Sessões abertas da mesma sala em volta do horário: a mais antiga é a que roda o robô. */
    @Query("""
            select s from BotSession s
            where s.meetingKey = :key and s.hostSessionId is null and s.status in :open
              and s.startsAt between :from and :to
            order by s.id
            """)
    List<BotSession> findHostCandidates(@Param("key") String key, @Param("open") Collection<BotStatus> open,
                                        @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to);

    /** Sessões abertas e sem sinal de vida desde {@code cutoff}: o robô morreu no meio. */
    @Query("select s from BotSession s where s.status in :statuses and s.updatedAt < :cutoff and s.hostSessionId is null")
    List<BotSession> findStale(@Param("statuses") Collection<BotStatus> statuses, @Param("cutoff") OffsetDateTime cutoff);

    /** Sessões AGENDADO de eventos que o robô ainda não pegou, para o agendador reconciliar. */
    List<BotSession> findByStatusAndCalendarEventIdIsNotNull(BotStatus status);
}
