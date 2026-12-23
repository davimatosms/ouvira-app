package app.ouvira.api.repository;

import app.ouvira.api.model.Feedback;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    boolean existsByUserId(Long userId);

    /** Feedback com o e-mail de quem mandou, mais novos primeiro. */
    @Query("""
            select f, u.email from Feedback f, AppUser u
            where u.id = f.userId
            order by f.createdAt desc, f.id desc
            """)
    List<Object[]> latestWithEmail(Pageable page);

    /** Tudo o que a pessoa enviou, para a exportação dos dados dela (#518). */
    List<Feedback> findByUserIdOrderByCreatedAtAsc(Long userId);
}
