package app.ouvira.api.repository;

import app.ouvira.api.model.Meeting;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    Optional<Meeting> findByIdAndOwnerId(Long id, Long ownerId);

    /** {@code q} e {@code status} nunca são nulos: texto vazio significa "sem filtro". */
    @Query("""
            select m from Meeting m
            where m.ownerId = :ownerId
              and lower(coalesce(m.title, '')) like lower(concat('%', :q, '%'))
              and (:status = '' or m.status = :status)
            order by m.createdAt desc, m.id desc
            """)
    List<Meeting> search(@Param("ownerId") Long ownerId, @Param("q") String q, @Param("status") String status);

    /** Reuniões com áudio guardado cujo prazo já passou. */
    List<Meeting> findByAudioPathIsNotNullAndAudioExpiresAtBefore(OffsetDateTime cutoff);

    List<Meeting> findByOwnerIdAndAudioPathIsNotNull(Long ownerId);

    List<Meeting> findByOwnerId(Long ownerId);

    @Transactional
    @Modifying
    @Query("update Meeting m set m.step = :step, m.progress = :progress where m.id = :id")
    void updateProgress(@Param("id") Long id, @Param("step") String step, @Param("progress") int progress);
}
