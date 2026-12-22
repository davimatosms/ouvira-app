package app.ouvira.api.repository;

import app.ouvira.api.dto.AdminMetricsResponse;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Consultas de leitura para as métricas do admin. JDBC direto: só agregações, sem entidades. */
@Repository
public class AdminMetricsRepository {

    /** Contagem por dia (UTC) de cada tipo de evento. */
    public record DayCounts(LocalDate date, long created, long done, long failed) {}

    private final JdbcTemplate jdbc;

    public AdminMetricsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long countUsers() {
        return count("select count(*) from app_user");
    }

    public long countNewUsers(OffsetDateTime since) {
        return count("select count(*) from app_user where created_at >= ?", since);
    }

    /** Pessoas que enviaram ao menos uma reunião na janela. */
    public long countActiveUsers(OffsetDateTime since) {
        return count("select count(distinct owner_id) from meeting where created_at >= ?", since);
    }

    public long countMeetings(OffsetDateTime since) {
        return count("select count(*) from meeting where created_at >= ?", since);
    }

    public Map<String, Long> meetingsByStatus(OffsetDateTime since) {
        return grouped("select status, count(*) from meeting where created_at >= ? group by status", since);
    }

    public Map<String, Long> meetingsBySource(OffsetDateTime since) {
        return grouped("select source, count(*) from meeting where created_at >= ? group by source", since);
    }

    /** Falhas por motivo; reunião falha sem código vira {@code UNKNOWN}. */
    public Map<String, Long> failuresByErrorCode(OffsetDateTime since) {
        return grouped("""
                select coalesce(error_code, 'UNKNOWN'), count(*) from meeting
                 where created_at >= ? and status = 'FAILED' group by 1 order by 2 desc
                """, since);
    }

    /** Segundos de cada job concluído (início do job até o fim) cujas reuniões foram criadas na janela. */
    public List<Double> processingSeconds(OffsetDateTime since) {
        return jdbc.query("""
                select extract(epoch from (j.updated_at - j.created_at))
                  from job j join meeting m on m.id = j.meeting_id
                 where j.status = 'DONE' and m.created_at >= ?
                """, (rs, i) -> rs.getDouble(1), since);
    }

    /** Duração em segundos das reuniões prontas criadas na janela. */
    public List<Integer> doneAudioSeconds(OffsetDateTime since) {
        return jdbc.query("select duration_s from meeting where created_at >= ? and status = 'DONE' and duration_s is not null",
                (rs, i) -> rs.getInt(1), since);
    }

    public long countQueuedJobs() {
        return count("select count(*) from job where status = 'QUEUED'");
    }

    public OffsetDateTime oldestQueuedJob() {
        // min() sempre devolve uma linha; sem job na fila ela vem nula (queryForObject aceita, findFirst não)
        return jdbc.queryForObject("select min(created_at) from job where status = 'QUEUED'", OffsetDateTime.class);
    }

    public long countFeedback(OffsetDateTime since) {
        return count("select count(*) from feedback where created_at >= ?", since);
    }

    public Double avgFeedbackRating(OffsetDateTime since) {
        // avg() sempre devolve uma linha; sem nota na janela ela vem nula
        return jdbc.queryForObject("select avg(rating)::float8 from feedback where created_at >= ? and rating is not null",
                Double.class, since);
    }

    /** Quantidade e nota média por tela; o contexto da extensão ("extensao 0.3.0 · meet") vira uma linha só. */
    public List<AdminMetricsResponse.FeedbackByContext> feedbackByContext(OffsetDateTime since) {
        return jdbc.query("""
                select case when context like 'extensao%' then 'extensao' else context end as c,
                       count(*) as n, round(avg(rating), 2)::float8
                  from feedback where created_at >= ? group by c order by n desc, c
                """, (rs, i) -> new AdminMetricsResponse.FeedbackByContext(rs.getString(1), rs.getLong(2),
                rs.getObject(3, Double.class)), since);
    }

    public List<DayCounts> meetingsPerDay(OffsetDateTime since) {
        return jdbc.query("""
                select (created_at at time zone 'UTC')::date as d, count(*),
                       count(*) filter (where status = 'DONE'), count(*) filter (where status = 'FAILED')
                  from meeting where created_at >= ? group by d order by d
                """, (rs, i) -> new DayCounts(rs.getObject(1, LocalDate.class), rs.getLong(2), rs.getLong(3), rs.getLong(4)), since);
    }

    public Map<LocalDate, Long> newUsersPerDay(OffsetDateTime since) {
        Map<LocalDate, Long> out = new LinkedHashMap<>();
        jdbc.query("select (created_at at time zone 'UTC')::date as d, count(*) from app_user where created_at >= ? group by d order by d",
                rs -> { out.put(rs.getObject(1, LocalDate.class), rs.getLong(2)); }, since);
        return out;
    }

    /** Totais da lista de espera (de sempre, não só da janela). */
    public record WaitlistCounts(long total, long external, OffsetDateTime lastExternalAt) {}

    /**
     * Conta a lista de espera. "Externos" são os cadastros cujo e-mail, sem o "+algo" do nome,
     * não está em {@code teamEmails} (os admins, que cadastram para testar).
     */
    public WaitlistCounts waitlist(Collection<String> teamEmails) {
        String team = String.join(",", teamEmails);
        return jdbc.queryForObject("""
                select count(*),
                       count(*) filter (where not equipe),
                       max(created_at) filter (where not equipe)
                  from (select created_at,
                               regexp_replace(lower(email), '\\+[^@]*@', '@') = any(string_to_array(?, ',')) as equipe
                          from waitlist) w
                """, (rs, i) -> new WaitlistCounts(rs.getLong(1), rs.getLong(2),
                rs.getObject(3, OffsetDateTime.class)), team);
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private Map<String, Long> grouped(String sql, OffsetDateTime since) {
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query(sql, rs -> { out.put(rs.getString(1), rs.getLong(2)); }, since);
        return out;
    }
}
