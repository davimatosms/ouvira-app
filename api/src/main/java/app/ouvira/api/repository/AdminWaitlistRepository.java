package app.ouvira.api.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Lista de espera para o painel do admin: só leitura, JDBC direto. */
@Repository
public class AdminWaitlistRepository {

    /** Uma inscrição. {@code team}: e-mail de um admin (com ou sem "+algo"). {@code inviteStatus}: nulo sem convite.
     * {@code referrals}: indicações dessa inscrição que já confirmaram o e-mail. */
    public record Row(long id, String email, String source, String utmMedium, String utmCampaign, String referrer,
                      OffsetDateTime createdAt, OffsetDateTime confirmedAt, boolean team, String inviteStatus,
                      long referrals) {}

    /** Inscrições de fora da equipe por origem ({@code source}; sem origem conta como "direto"). */
    public record SourceCount(String source, long total, long confirmed) {}

    private static final String TEAM = "regexp_replace(w.email, '\\+[^@]*@', '@') = any(string_to_array(?, ','))";

    private final JdbcTemplate jdbc;

    public AdminWaitlistRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Mais recentes primeiro. Os e-mails da lista já são guardados em minúsculas. O estado do convite segue
     * {@code Invite.status(now)}: usado, revogado, vencido ou pendente.
     * Convite da pessoa = o ligado à inscrição ou enviado ao mesmo e-mail; havendo mais de um, vale o usado, depois o
     * pendente, depois o mais recente (uma linha por inscrição).
     */
    public List<Row> page(Collection<String> teamEmails, OffsetDateTime now, int limit, int offset) {
        return jdbc.query("""
                select w.id, w.email, w.source, w.utm_medium, w.utm_campaign, w.referrer, w.created_at, w.confirmed_at, %s as team,
                       case when i.id is null then null
                            when i.used_at is not null then 'USED'
                            when i.revoked_at is not null then 'REVOKED'
                            when i.expires_at <= ? then 'EXPIRED'
                            else 'PENDING' end,
                       (select count(*) from waitlist r where r.referred_by = w.id and r.confirmed_at is not null)
                  from waitlist w
                  left join lateral (
                        select * from invite c where c.waitlist_id = w.id or c.email = w.email
                         order by (c.used_at is not null) desc, (c.revoked_at is null and c.expires_at > ?) desc,
                                  c.created_at desc, c.id desc
                         limit 1) i on true
                 order by w.created_at desc, w.id desc
                 limit ? offset ?
                """.formatted(TEAM),
                (rs, n) -> new Row(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getObject(7, OffsetDateTime.class),
                        rs.getObject(8, OffsetDateTime.class), rs.getBoolean(9), rs.getString(10), rs.getLong(11)),
                String.join(",", teamEmails), now, now, limit, offset);
    }

    /** Até 20 origens, da que mais trouxe gente para a que menos. Cadastros da equipe ficam de fora. */
    public List<SourceCount> bySource(Collection<String> teamEmails) {
        return jdbc.query("""
                select coalesce(w.source, 'direto') as origem, count(*), count(w.confirmed_at)
                  from waitlist w
                 where not (%s)
                 group by origem
                 order by count(*) desc, origem
                 limit 20
                """.formatted(TEAM),
                (rs, n) -> new SourceCount(rs.getString(1), rs.getLong(2), rs.getLong(3)),
                String.join(",", teamEmails));
    }

    public long count() {
        Long n = jdbc.queryForObject("select count(*) from waitlist", Long.class);
        return n == null ? 0 : n;
    }
}
