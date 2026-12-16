package app.ouvira.api.repository;

import app.ouvira.api.model.LoginCode;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginCodeRepository extends JpaRepository<LoginCode, Long> {
    Optional<LoginCode> findTopByEmailOrderByCreatedAtDesc(String email);
    long countByEmailAndCreatedAtAfter(String email, Instant since);
    void deleteByEmailAndCreatedAtBefore(String email, Instant before);

    /** Apaga os códigos que venceram antes de {@code before} (limpeza diária). */
    @Modifying
    @Query(value = "DELETE FROM login_code WHERE expires_at < :before", nativeQuery = true)
    int deleteExpiredBefore(@Param("before") Instant before);
}
