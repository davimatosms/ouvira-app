package app.ouvira.api.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Histórico do Perguntar (tabela {@code ask_history}). As citações vão como JSON já serializado. */
@Repository
public class AskHistoryRepository {

    /** {@code publicId}: o id que sai na API (#161). */
    public record Row(long id, String question, String answer, String citationsJson, OffsetDateTime createdAt,
                      java.util.UUID publicId) {
        public Row(long id, String question, String answer, String citationsJson, OffsetDateTime createdAt) {
            this(id, question, answer, citationsJson, createdAt, null);
        }
    }

    private final JdbcTemplate jdbc;

    public AskHistoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long userId, String question, String answer, String citationsJson) {
        jdbc.update("INSERT INTO ask_history (user_id, question, answer, citations_json) VALUES (?, ?, ?, ?::jsonb)",
                userId, question, answer, citationsJson);
    }

    /** As perguntas da pessoa, mais nova primeiro. */
    public List<Row> findByUser(long userId, int limit) {
        return jdbc.query("""
                SELECT id, question, answer, citations_json::text, created_at, public_id FROM ask_history
                WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT ?
                """, (rs, i) -> new Row(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getObject(5, OffsetDateTime.class), rs.getObject(6, java.util.UUID.class)), userId, limit);
    }

    /**
     * Apaga as perguntas da pessoa que citam a reunião. Chamado quando a reunião é apagada, para os trechos
     * dela não ficarem guardados no histórico. Devolve quantas apagou.
     */
    public int deleteCitingMeeting(long userId, long meetingId, java.util.UUID meetingPublicId) {
        // Citações antigas guardam o número; as novas, o id público (#161).
        return jdbc.update("DELETE FROM ask_history WHERE user_id = ? AND (citations_json @> ?::jsonb OR citations_json @> ?::jsonb)",
                userId, "[{\"meetingId\":\"" + meetingId + "\"}]",
                "[{\"meetingId\":\"" + meetingPublicId + "\"}]");
    }

    /** Apaga só se a pergunta for da pessoa. Devolve se apagou. */
    public boolean delete(long userId, long id) {
        return jdbc.update("DELETE FROM ask_history WHERE id = ? AND user_id = ?", id, userId) > 0;
    }

    /** Igual ao {@link #delete(long, long)}, pelo id público (#161). */
    public boolean deleteByPublicId(long userId, java.util.UUID publicId) {
        return jdbc.update("DELETE FROM ask_history WHERE public_id = ? AND user_id = ?", publicId, userId) > 0;
    }
}
