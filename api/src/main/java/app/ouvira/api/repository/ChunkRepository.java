package app.ouvira.api.repository;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trechos das reuniões para a busca (tabela {@code chunk}). SQL nativo por causa do pgvector e do tsvector.
 * Toda leitura filtra por {@code owner_id}: cada pessoa só enxerga os próprios trechos.
 */
@Repository
public class ChunkRepository {

    /** Trecho para gravar. */
    public record NewChunk(int startMs, int endMs, List<Long> speakerIds, String text, float[] embedding) {}

    /** Trecho encontrado, já com o título da reunião. */
    /** {@code meetingPublicId}: id público da reunião (#161), o que vai na citação. */
    public record Hit(long meetingId, String meetingTitle, int startMs, String text, java.util.UUID meetingPublicId) {
        public Hit(long meetingId, String meetingTitle, int startMs, String text) {
            this(meetingId, meetingTitle, startMs, text, null);
        }
    }

    private final JdbcTemplate jdbc;

    public ChunkRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void replaceMeeting(long ownerId, long meetingId, String model, List<NewChunk> chunks) {
        jdbc.update("DELETE FROM chunk WHERE meeting_id = ? AND owner_id = ?", meetingId, ownerId);
        if (chunks.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO chunk (meeting_id, owner_id, start_ms, end_ms, speaker_ids, text, embedding, embedding_model)
                VALUES (?, ?, ?, ?, ?, ?, ?::vector, ?)
                """, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                NewChunk c = chunks.get(i);
                Array speakers = ps.getConnection().createArrayOf("bigint", c.speakerIds().toArray());
                ps.setLong(1, meetingId);
                ps.setLong(2, ownerId);
                ps.setInt(3, c.startMs());
                ps.setInt(4, c.endMs());
                ps.setArray(5, speakers);
                ps.setString(6, c.text());
                ps.setString(7, vector(c.embedding()));
                ps.setString(8, model);
            }

            @Override
            public int getBatchSize() {
                return chunks.size();
            }
        });
    }

    /**
     * Reuniões prontas (DONE) com transcrição cujos trechos faltam ou vieram de outro modelo de embeddings,
     * da mais antiga para a mais nova. {@code skip} são ids já tentados nesta execução da API (falha ou texto vazio).
     */
    public List<Long> meetingsToReindex(String model, List<Long> skip, int limit) {
        return jdbc.query(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    SELECT m.id FROM meeting m
                    WHERE m.status = 'DONE'
                      AND EXISTS (SELECT 1 FROM segment s WHERE s.meeting_id = m.id)
                      AND (NOT EXISTS (SELECT 1 FROM chunk c WHERE c.meeting_id = m.id)
                           OR EXISTS (SELECT 1 FROM chunk c WHERE c.meeting_id = m.id
                                      AND c.embedding_model IS DISTINCT FROM ?))
                      AND NOT (m.id = ANY (?))
                    ORDER BY m.id
                    LIMIT ?
                    """);
            ps.setString(1, model);
            ps.setArray(2, con.createArrayOf("bigint", skip.toArray()));
            ps.setInt(3, limit);
            return ps;
        }, (rs, i) -> rs.getLong(1));
    }

    /**
     * Busca híbrida das reuniões de {@code ownerId}: vetorial (pgvector, cosseno) + texto
     * (tsvector 'portuguese'), combinadas por Reciprocal Rank Fusion.
     * {@code tsQuery} é uma consulta {@code to_tsquery} já saneada (palavras unidas por " | "); vazia = só vetorial.
     */
    public List<Hit> search(long ownerId, float[] embedding, String tsQuery, int limit) {
        String vec = vector(embedding);
        String ts = tsQuery == null ? "" : tsQuery;
        return jdbc.query("""
                WITH sem AS (
                    SELECT c.id, row_number() OVER (ORDER BY c.embedding <=> ?::vector) AS rnk
                    FROM chunk c
                    WHERE c.owner_id = ? AND c.embedding IS NOT NULL
                    ORDER BY c.embedding <=> ?::vector
                    LIMIT 20
                ), fts AS (
                    SELECT c.id, row_number() OVER (ORDER BY ts_rank(c.tsv, q.query) DESC) AS rnk
                    FROM chunk c, (SELECT to_tsquery('portuguese', ?) AS query) q
                    WHERE c.owner_id = ? AND ?::text <> '' AND c.tsv @@ q.query
                    ORDER BY ts_rank(c.tsv, q.query) DESC
                    LIMIT 20
                )
                SELECT c.meeting_id, m.title, c.start_ms, c.text, m.public_id
                FROM chunk c
                JOIN meeting m ON m.id = c.meeting_id AND m.owner_id = c.owner_id
                LEFT JOIN sem ON sem.id = c.id
                LEFT JOIN fts ON fts.id = c.id
                WHERE c.owner_id = ? AND (sem.id IS NOT NULL OR fts.id IS NOT NULL)
                ORDER BY coalesce(1.0 / (60 + sem.rnk), 0) + coalesce(1.0 / (60 + fts.rnk), 0) DESC, c.id
                LIMIT ?
                """,
                (rs, i) -> new Hit(rs.getLong("meeting_id"), rs.getString("title"), rs.getInt("start_ms"), rs.getString("text"),
                        rs.getObject("public_id", java.util.UUID.class)),
                vec, ownerId, vec, ts, ownerId, ts, ownerId, limit);
    }

    static String vector(float[] v) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
