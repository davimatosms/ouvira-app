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

    /**
     * Reserva a única abertura automática do feedback: 1 para quem chegou primeiro, 0 dali em diante.
     * Também dá 0, sem gastar a reserva, enquanto a pessoa pode estar gravando: reunião ao vivo, robô na sala, ou
     * extensão que começou a gravar nas últimas 12 h e ainda não mandou a reunião (sem notas ao vivo é o único sinal).
     */
    @Modifying
    @Query(value = """
            UPDATE app_user u SET feedback_prompted_at = :at
             WHERE u.id = :id AND u.feedback_prompted_at IS NULL
               AND NOT EXISTS (SELECT 1 FROM meeting m WHERE m.owner_id = u.id AND m.status = 'LIVE')
               AND NOT EXISTS (SELECT 1 FROM bot_session b WHERE b.owner_id = u.id
                                AND b.status IN ('ENTRANDO', 'SALA_DE_ESPERA', 'GRAVANDO'))
               AND (u.extension_recording_at IS NULL
                    OR u.extension_recording_at < now() - interval '12 hours'
                    OR EXISTS (SELECT 1 FROM meeting m WHERE m.owner_id = u.id AND m.source = 'extension'
                                AND m.created_at > u.extension_recording_at))
            """, nativeQuery = true)
    int claimFeedbackPrompt(@Param("id") long id, @Param("at") java.time.Instant at);
}
