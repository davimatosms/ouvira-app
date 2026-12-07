package app.ouvira.api.repository;

import app.ouvira.api.model.McpToken;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface McpTokenRepository extends JpaRepository<McpToken, Long> {

    List<McpToken> findByOwnerIdAndRevokedAtIsNullOrderByIdDesc(Long ownerId);

    Optional<McpToken> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<McpToken> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    long countByOwnerIdAndRevokedAtIsNull(Long ownerId);
}
