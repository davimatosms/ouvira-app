package app.ouvira.api.repository;

import app.ouvira.api.model.Team;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamRepository extends JpaRepository<Team, Long> {

    @Query("""
            select t from Team t
            where t.id in (select m.teamId from TeamMember m where m.userId = :userId)
            order by lower(t.name), t.id
            """)
    List<Team> findAllOfUser(@Param("userId") Long userId);
}
