package app.ouvira.api.repository;

import app.ouvira.api.model.ShareLink;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShareLinkRepository extends JpaRepository<ShareLink, Long> {

    Optional<ShareLink> findByMeetingId(Long meetingId);

    Optional<ShareLink> findByToken(String token);

    /** DELETE direto no banco (sem carregar a entidade), para o INSERT seguinte não bater no índice único. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ShareLink s where s.meetingId = :meetingId")
    int deleteByMeetingId(@Param("meetingId") Long meetingId);
}
