package app.ouvira.api.repository;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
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

    /** Uma semana (segunda-feira) já agregada; métricas nulas quando o JSON não trazia o campo. */
    public record WeekRow(LocalDate weekStart, int meetings, int identified, Double wordsPerMinute,
                          Double fillersPerMinute, Double longestMonologueSec, Double interruptionsMade,
                          Double engagement, Double sentiment) {}

    /**
     * Agregação por semana das reuniões prontas da dona desde {@code from}. Em cada reunião vale o falante cujo
     * nome dado bate com {@code exactNames} (nome inteiro) ou {@code firstNames} (nome de uma palavra só), todos
     * em minúsculas; sem ninguém assim, valem todos os falantes. Só entra relatório da versão {@code version}.
     * Sentimento: o do falante (número N = posição por id) ou, sem identificação, o clima da reunião.
     */
    public List<WeekRow> weekly(long ownerId, OffsetDateTime from, int version, List<String> exactNames,
                                List<String> firstNames) {
        return jdbc.query(con -> {
            PreparedStatement ps = con.prepareStatement(WEEKLY_SQL);
            Array exact = con.createArrayOf("text", exactNames.toArray());
            Array first = con.createArrayOf("text", firstNames.toArray());
            ps.setArray(1, exact);
            ps.setArray(2, first);
            ps.setInt(3, version);
            ps.setLong(4, ownerId);
            ps.setObject(5, from);
            return ps;
        }, (rs, i) -> new WeekRow(rs.getObject(1, LocalDate.class), rs.getInt(2), rs.getInt(3), num(rs, 4), num(rs, 5),
                num(rs, 6), num(rs, 7), num(rs, 8), num(rs, 9)));
    }

    private static Double num(java.sql.ResultSet rs, int col) throws SQLException {
        double v = rs.getDouble(col);
        return rs.wasNull() ? null : Math.round(v * 100.0) / 100.0;
    }

    private static final String WEEKLY_SQL = """
            with base as (
              select m.id as meeting_id,
                     (date_trunc('week', m.created_at at time zone 'America/Sao_Paulo'))::date as wk,
                     e.stats as stats,
                     coalesce(sp.display_name is not null
                              and (lower(btrim(sp.display_name)) = any(?::text[])
                                   or (position(' ' in btrim(sp.display_name)) = 0
                                       and lower(btrim(sp.display_name)) = any(?::text[]))), false) as is_me,
                     (sm.sentiment_json -> 'tone' ->> 'score')::float8 as tone_score,
                     (select (x.v ->> 'score')::float8
                        from jsonb_array_elements(coalesce(sm.sentiment_json -> 'speakers', '[]'::jsonb)) as x(v)
                       where (x.v ->> 'speaker')::int = sp.pos limit 1) as speaker_score
                from meeting m
                join coach_report cr on cr.meeting_id = m.id and cr.version = ?
                cross join lateral jsonb_array_elements(cr.report_json) as e(stats)
                left join (select id, meeting_id, label, display_name,
                                  row_number() over (partition by meeting_id order by id) as pos
                             from speaker) sp
                       on sp.meeting_id = m.id and sp.label = e.stats ->> 'speaker'
                left join summary sm on sm.meeting_id = m.id
               where m.owner_id = ? and m.status = 'DONE' and m.created_at >= ?
            ), pick as (
              select base.*, bool_or(is_me) over (partition by meeting_id) as any_me from base
            )
            select wk,
                   count(distinct meeting_id)::int,
                   (count(distinct meeting_id) filter (where any_me))::int,
                   avg((stats ->> 'wordsPerMinute')::float8),
                   avg((stats ->> 'fillersPerMinute')::float8),
                   avg((stats ->> 'longestMonologueSec')::float8),
                   avg((stats ->> 'interruptionsMade')::float8),
                   avg((stats -> 'engagement' ->> 'score')::float8),
                   avg(case when any_me then speaker_score else tone_score end)
              from pick
             where (any_me and is_me) or not any_me
             group by wk
             order by wk
            """;
}
