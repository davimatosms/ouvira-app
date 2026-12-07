package app.ouvira.api.repository;

import app.ouvira.api.model.Subscription;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByStripeSubscriptionId(String stripeSubscriptionId);

    /** A assinatura em vigor (não cancelada) do dono; há no máximo uma (índice único parcial). */
    @Query("select s from Subscription s where s.ownerType = :type and s.ownerId = :id and s.status <> 'cancelada'")
    Optional<Subscription> findCurrent(@Param("type") String ownerType, @Param("id") Long ownerId);

    /** Assinaturas de equipe que dão plano a quem tem licença em alguma equipe. */
    @Query(nativeQuery = true, value = """
            select s.* from subscription s
            where s.owner_type = 'TEAM' and s.status in ('ativa', 'em_atraso')
              and exists (select 1 from seat_assignment a where a.team_id = s.owner_id and a.user_id = :userId)
            """)
    List<Subscription> findTeamPlansWithSeat(@Param("userId") Long userId);

    /** Assinaturas em vigor das equipes de que a pessoa é dona. */
    @Query("""
            select s from Subscription s
            where s.ownerType = 'TEAM' and s.status <> 'cancelada'
              and s.ownerId in (select t.id from Team t where t.ownerId = :userId)
            """)
    List<Subscription> findCurrentOwnedTeamPlans(@Param("userId") Long userId);
}
