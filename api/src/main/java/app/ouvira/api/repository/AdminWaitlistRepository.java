package app.ouvira.api.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Lista de espera para o painel do admin: só leitura, JDBC direto. */
@Repository
public class AdminWaitlistRepository {

    /** Uma inscrição. {@code team}: e-mail de um admin (com ou sem "+algo"). {@code inviteStatus}: nulo sem convite. */
    public record Row(long id, String email, String source, OffsetDateTime createdAt, OffsetDateTime confirmedAt,
                      boolean team, String inviteStatus) {}

    private static final String TEAM = "regexp_replace(w.email, '\\+[^@]*@', '@') = any(string_to_array(?, ','))";

    private final JdbcTemplate jdbc;

    public AdminWaitlistRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Mais recentes primeiro. Os e-mails da lista já são guardados em minúsculas. O estado do convite segue
     * {@code Invite.status(now)}: usado, revogado, vencido ou pendente.
     */
    public List<Row> page(Collection<String> teamEmails, OffsetDateTime now, int limit, int offset) {
        return jdbc.query("""
                select w.id, w.email, w.source, w.created_at, w.confirmed_at, %s as team,
                       case when i.id is null then null
                            when i.used_at is not null then 'USED'
                            when i.revoked_at is not null then 'REVOKED'
                            when i.expires_at <= ? then 'EXPIRED'
                            else 'PENDING' end
                  from waitlist w
                  left join invite i on i.waitlist_id = w.id
                 order by w.created_at desc, w.id desc
                 limit ? offset ?
                """.formatted(TEAM),
                (rs, n) -> new Row(rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getObject(4, OffsetDateTime.class), rs.getObject(5, OffsetDateTime.class),
                        rs.getBoolean(6), rs.getString(7)),
                String.join(",", teamEmails), now, limit, offset);
    }

    public long count() {
        Long n = jdbc.queryForObject("select count(*) from waitlist", Long.class);
        return n == null ? 0 : n;
    }
}
