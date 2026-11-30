package app.ouvira.api.repository;

import app.ouvira.api.model.LoginCode;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginCodeRepository extends JpaRepository<LoginCode, Long> {
    Optional<LoginCode> findTopByEmailOrderByCreatedAtDesc(String email);
    long countByEmailAndCreatedAtAfter(String email, Instant since);
    void deleteByEmailAndCreatedAtBefore(String email, Instant before);
}
