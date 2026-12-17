package app.ouvira.api.repository;

import app.ouvira.api.model.TranscriptLink;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TranscriptLinkRepository extends JpaRepository<TranscriptLink, Long> {

    Optional<TranscriptLink> findByMeetingId(Long meetingId);

    Optional<TranscriptLink> findByToken(String token);
}
