package app.ouvira.api.repository;

import app.ouvira.api.dto.MeetingExportResponse;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Histórico dos envios de reuniões para as integrações (tabela {@code meeting_export}). */
@Repository
public class MeetingExportRepository {

    private final JdbcTemplate jdbc;

    public MeetingExportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(long ownerId, long meetingId, String tipo, String conteudo, String targetId, int created, String url) {
        jdbc.update("""
                INSERT INTO meeting_export (meeting_id, owner_id, tipo, conteudo, target_id, created_count, url)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, meetingId, ownerId, tipo, conteudo, targetId, created, url);
    }

    /** Os envios da reunião, mais novo primeiro. Quem chama já conferiu o dono. */
    public List<MeetingExportResponse> findByMeeting(long meetingId, int limit) {
        return jdbc.query("""
                SELECT tipo, conteudo, created_count, url, created_at FROM meeting_export
                WHERE meeting_id = ? ORDER BY created_at DESC, id DESC LIMIT ?
                """, (rs, i) -> new MeetingExportResponse(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4),
                rs.getObject(5, OffsetDateTime.class)), meetingId, limit);
    }

    /** Se a reunião já foi enviada com esse serviço, conteúdo e destino. */
    public boolean alreadySent(long meetingId, String tipo, String conteudo, String targetId) {
        Boolean found = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM meeting_export
                               WHERE meeting_id = ? AND tipo = ? AND conteudo = ? AND target_id = ?)
                """, Boolean.class, meetingId, tipo, conteudo, targetId);
        return Boolean.TRUE.equals(found);
    }
}
