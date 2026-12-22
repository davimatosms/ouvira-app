package app.ouvira.api.repository;

import app.ouvira.api.model.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    Optional<AppUser> findByGoogleSub(String googleSub);

    /** Chave interna pelo id público (#161). */
    @Query("select u.id from AppUser u where u.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") java.util.UUID publicId);

    /** Versão da sessão (#174); vazio se a conta não existe mais. */
    @Query(value = "SELECT token_version FROM app_user WHERE id = :id", nativeQuery = true)
    Optional<Integer> findTokenVersion(@Param("id") long id);

    /** Sobe a versão da sessão: todo JWT emitido antes deixa de valer. */
    @Modifying
    @Query(value = "UPDATE app_user SET token_version = token_version + 1 WHERE id = :id", nativeQuery = true)
    int bumpTokenVersion(@Param("id") long id);

    /** Reserva a única abertura automática do feedback: 1 para quem chegou primeiro, 0 dali em diante. */
    @Modifying
    @Query(value = "UPDATE app_user SET feedback_prompted_at = :at WHERE id = :id AND feedback_prompted_at IS NULL", nativeQuery = true)
    int claimFeedbackPrompt(@Param("id") long id, @Param("at") java.time.Instant at);
}
