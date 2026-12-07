package app.ouvira.api.repository;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Licenças das assinaturas de equipe entregues a membros (tabela {@code seat_assignment}). */
@Repository
public class SeatAssignmentRepository {

    private final JdbcClient jdbc;

    public SeatAssignmentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Long> userIdsOf(long teamId) {
        return jdbc.sql("SELECT user_id FROM seat_assignment WHERE team_id = :t ORDER BY assigned_at, user_id")
                .param("t", teamId).query(Long.class).list();
    }

    public long countByTeamId(long teamId) {
        return jdbc.sql("SELECT count(*) FROM seat_assignment WHERE team_id = :t").param("t", teamId)
                .query(Long.class).single();
    }

    public boolean existsByTeamIdAndUserId(long teamId, long userId) {
        return jdbc.sql("SELECT count(*) FROM seat_assignment WHERE team_id = :t AND user_id = :u")
                .param("t", teamId).param("u", userId).query(Long.class).single() > 0;
    }

    public void assign(long teamId, long userId) {
        jdbc.sql("INSERT INTO seat_assignment (team_id, user_id) VALUES (:t, :u) ON CONFLICT DO NOTHING")
                .param("t", teamId).param("u", userId).update();
    }

    public void deleteByTeamIdAndUserId(long teamId, long userId) {
        jdbc.sql("DELETE FROM seat_assignment WHERE team_id = :t AND user_id = :u")
                .param("t", teamId).param("u", userId).update();
    }
}
