package app.ouvira.api.repository;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Cache do coach (tabela {@code coach_report}, JSONB). JDBC direto: o JSON entra e sai como texto. */
@Repository
public class CoachReportRepository {

    /** Relatório já calculado e a versão das regras que o gerou. */
    public record Cached(int version, String json) {}

    private final JdbcTemplate jdbc;

    public CoachReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Cached> find(long meetingId) {
        return jdbc.query("select version, report_json::text from coach_report where meeting_id = ?",
                        (rs, i) -> new Cached(rs.getInt(1), rs.getString(2)), meetingId)
                .stream().findFirst();
    }

    public void save(long meetingId, int version, String json) {
        jdbc.update("""
                insert into coach_report (meeting_id, version, report_json, computed_at)
                values (?, ?, cast(? as jsonb), now())
                on conflict (meeting_id) do update
                   set version = excluded.version, report_json = excluded.report_json, computed_at = now()
                """, meetingId, version, json);
    }
}
