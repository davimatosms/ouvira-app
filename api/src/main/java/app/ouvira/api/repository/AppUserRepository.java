package app.ouvira.api.repository;

import app.ouvira.api.model.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    Optional<AppUser> findByGoogleSub(String googleSub);

    /** Chave interna pelo id público (#161). */
    @Query("select u.id from AppUser u where u.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") java.util.UUID publicId);
}
