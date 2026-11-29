package app.ouvira.api.repository;

import app.ouvira.api.model.WaitlistEntry;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {
    Optional<WaitlistEntry> findByEmail(String email);
    Optional<WaitlistEntry> findByConfirmToken(String confirmToken);
}
