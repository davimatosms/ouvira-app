package app.ouvira.api.repository;

import app.ouvira.api.model.McpToken;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface McpTokenRepository extends JpaRepository<McpToken, Long> {

    /** Chave interna pelo id público (#161). */
    @org.springframework.data.jpa.repository.Query("select x.id from McpToken x where x.publicId = :publicId")
    java.util.Optional<Long> findIdByPublicId(@org.springframework.data.repository.query.Param("publicId") java.util.UUID publicId);


    List<McpToken> findByOwnerIdAndRevokedAtIsNullOrderByIdDesc(Long ownerId);

    Optional<McpToken> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<McpToken> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    long countByOwnerIdAndRevokedAtIsNull(Long ownerId);
}
