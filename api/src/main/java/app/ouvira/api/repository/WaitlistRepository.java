package app.ouvira.api.repository;

import app.ouvira.api.model.WaitlistEntry;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {
    Optional<WaitlistEntry> findByEmail(String email);
    Optional<WaitlistEntry> findByConfirmToken(String confirmToken);
    Optional<WaitlistEntry> findByRefCode(String refCode);
    boolean existsByRefCode(String refCode);

    /** Indicações dessa inscrição que já confirmaram o e-mail. */
    @Query(value = "SELECT count(*) FROM waitlist WHERE referred_by = :id AND confirmed_at IS NOT NULL", nativeQuery = true)
    long countConfirmedReferrals(@Param("id") long id);

    /**
     * Posição na fila do beta, na mesma ordem dos convites ({@link InviteRepository#lockNextToInvite}):
     * mais indicações confirmadas primeiro, depois a data de inscrição. Vazio se a inscrição não está na fila
     * (não confirmou, já foi convidada ou já tem conta).
     */
    @Query(value = """
            WITH fila AS (
                SELECT w.id, w.created_at,
                       (SELECT count(*) FROM waitlist r WHERE r.referred_by = w.id AND r.confirmed_at IS NOT NULL) AS refs
                FROM waitlist w
                WHERE w.confirmed_at IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM invite i WHERE i.waitlist_id = w.id OR i.email = w.email)
                  AND NOT EXISTS (SELECT 1 FROM app_user u WHERE u.email = w.email)
            )
            SELECT pos FROM (SELECT id, row_number() OVER (ORDER BY refs DESC, created_at, id) AS pos FROM fila) o
            WHERE o.id = :id
            """, nativeQuery = true)
    Optional<Long> queuePosition(@Param("id") long id);
}
