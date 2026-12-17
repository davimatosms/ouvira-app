package app.ouvira.api.repository;

import app.ouvira.api.model.Invite;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InviteRepository extends JpaRepository<Invite, Long> {

    Optional<Invite> findByCodeHash(String codeHash);

    Optional<Invite> findFirstByEmailOrderByCreatedAtDescIdDesc(String email);

    List<Invite> findAllByOrderByCreatedAtDescIdDesc();

    /**
     * Ids da lista de espera a convidar: sem convite e sem conta (confirmar o e-mail é opcional; a vaga vale desde a
     * inscrição). Quem tem mais indicações confirmadas vem primeiro; no empate, a ordem de inscrição.
     * {@code SKIP LOCKED} evita convidar a mesma pessoa em duas chamadas de admin ao mesmo tempo.
     */
    @Query(value = """
            SELECT w.id FROM waitlist w
            WHERE NOT EXISTS (SELECT 1 FROM invite i WHERE i.waitlist_id = w.id OR i.email = w.email)
              AND NOT EXISTS (SELECT 1 FROM app_user u WHERE u.email = w.email)
            ORDER BY (SELECT count(*) FROM waitlist r WHERE r.referred_by = w.id AND r.confirmed_at IS NOT NULL) DESC,
                     w.created_at, w.id
            LIMIT :n
            FOR UPDATE OF w SKIP LOCKED
            """, nativeQuery = true)
    List<Long> lockNextToInvite(@Param("n") int n);

    /** Quantas pessoas da lista de espera ainda podem ser convidadas (mesmo filtro de {@link #lockNextToInvite}). */
    @Query(value = """
            SELECT count(*) FROM waitlist w
            WHERE NOT EXISTS (SELECT 1 FROM invite i WHERE i.waitlist_id = w.id OR i.email = w.email)
              AND NOT EXISTS (SELECT 1 FROM app_user u WHERE u.email = w.email)
            """, nativeQuery = true)
    long countToInvite();

    /** Consome o convite só se ainda estiver pendente. Devolve 1 se consumiu, 0 se alguém chegou antes. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Invite i set i.usedAt = :now, i.usedByEmail = :email
            where i.id = :id and i.usedAt is null and i.revokedAt is null and i.expiresAt > :now
            """)
    int markUsed(@Param("id") long id, @Param("email") String email, @Param("now") Instant now);
}
