package app.ouvira.api.repository;

import org.springframework.data.jpa.repository.Modifying;
import app.ouvira.api.model.Job;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Fila de jobs no Postgres. As consultas com lock precisam rodar dentro de uma transação. */
public interface JobQueueRepository extends JpaRepository<Job, Long> {

    /** Próximo job pronto. Quem já está travado por outro worker é pulado. */
    @Query(value = """
            SELECT * FROM job
            WHERE status = 'QUEUED' AND run_after <= now()
            ORDER BY id
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<Job> lockNext();

    /** Jobs em PROCESSING com lock mais antigo que o limite (o worker morreu no meio). */
    @Query(value = """
            SELECT * FROM job
            WHERE status = 'PROCESSING' AND locked_at < :cutoff
            ORDER BY id
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<Job> lockStuck(@Param("cutoff") OffsetDateTime cutoff);

    /** Há job sendo processado agora? Tarefas de fundo pesadas esperam para não disputar a CPU com ele. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM job WHERE status = 'PROCESSING')", nativeQuery = true)
    boolean anyProcessing();

    Optional<Job> findFirstByMeetingIdOrderByIdDesc(Long meetingId);

    List<Job> findByMeetingId(Long meetingId);

    /** Jobs com áudio ainda guardado (falhas esperando reprocesso) das reuniões de uma pessoa. */
    @Query("select j from Job j where j.audioPath is not null and j.meetingId in "
            + "(select m.id from Meeting m where m.ownerId = :ownerId)")
    List<Job> findWithAudioByOwner(@Param("ownerId") Long ownerId);

    /** Quantos jobs estão na frente: fila anterior mais o que está processando. */
    @Query(value = """
            SELECT count(*) FROM job
            WHERE (status = 'QUEUED' AND id < :id) OR (status = 'PROCESSING' AND id <> :id)
            """, nativeQuery = true)
    long countAhead(@Param("id") Long id);

    /** Segundos de áudio dos jobs na frente; os que ainda não têm duração medida valem {@code fallback}. */
    @Query(value = """
            SELECT COALESCE(SUM(COALESCE(audio_seconds, :fallback)), 0) FROM job
            WHERE (status = 'QUEUED' AND id < :id) OR (status = 'PROCESSING' AND id <> :id)
            """, nativeQuery = true)
    long sumAudioSecondsAhead(@Param("id") Long id, @Param("fallback") int fallback);

    /** Antes de apagar a reunião: guarda o que os jobs dela contaram no dia do envio (#523). */
    @Modifying
    @Query(value = """
            INSERT INTO deleted_usage (owner_id, job_created_at, audio_seconds)
            SELECT m.owner_id, j.created_at, j.audio_seconds FROM job j JOIN meeting m ON m.id = j.meeting_id
            WHERE m.id = :meetingId AND j.audio_seconds IS NOT NULL
            """, nativeQuery = true)
    void keepDailyUsage(@Param("meetingId") Long meetingId);
}
