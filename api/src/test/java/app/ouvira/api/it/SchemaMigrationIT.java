package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** As migrations sobem num banco vazio (o do CI nasce limpo a cada execução) e o schema fica como o código espera. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class SchemaMigrationIT extends PostgresIT {

    @Autowired
    Flyway flyway;

    @Test
    void todasAsMigrationsForamAplicadasComSucesso() throws IOException {
        int arquivos = new PathMatchingResourcePatternResolver()
                .getResources("classpath:db/migration/V*__*.sql").length;
        MigrationInfo[] aplicadas = flyway.info().applied();

        assertTrue(arquivos > 0);
        assertEquals(arquivos, aplicadas.length, "cada arquivo de migration vira uma linha no histórico");
        assertTrue(Arrays.stream(aplicadas).allMatch(m -> m.getState() == MigrationState.SUCCESS),
                () -> "migration com falha: " + Arrays.toString(aplicadas));
        assertEquals(0, flyway.info().pending().length);
    }

    @Test
    void pgvectorEstaInstalado() {
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM pg_extension WHERE extname = 'vector'", Integer.class));
        // o tipo funciona de verdade (distância de cosseno do RAG)
        Double d = jdbc.queryForObject("SELECT '[1,0,0]'::vector <=> '[0,1,0]'::vector", Double.class);
        assertEquals(1.0, d, 1e-9);
    }

    @Test
    void tabelasDoMvpExistem() {
        List<String> tabelas = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);
        for (String t : List.of("app_user", "meeting", "speaker", "segment", "summary", "task", "chunk",
                "share_link", "job", "groq_usage", "waitlist", "login_code", "invite", "feedback", "admin_alert", "meeting_export",
                "ask_history")) {
            assertTrue(tabelas.contains(t), "falta a tabela " + t);
        }
    }

    /** #161: as tabelas cujos ids saem na API têm um id público UUID, obrigatório e único, preenchido pelo banco. */
    @Test
    void idsPublicosSaoUuidObrigatoriosEUnicos() {
        List<String> tabelas = List.of("meeting", "task", "team", "team_invite", "app_user", "webhook_endpoint",
                "webhook_delivery", "mcp_token", "ask_history", "bot_session", "calendar_event");
        for (String t : tabelas) {
            Map<String, Object> col = jdbc.queryForMap("SELECT data_type, is_nullable, column_default FROM information_schema.columns "
                    + "WHERE table_schema = 'public' AND table_name = ? AND column_name = 'public_id'", t);
            assertEquals("uuid", col.get("data_type"), t);
            assertEquals("NO", col.get("is_nullable"), t);
            assertTrue(String.valueOf(col.get("column_default")).contains("gen_random_uuid"), t);
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM pg_indexes WHERE tablename = ? "
                    + "AND indexdef LIKE 'CREATE UNIQUE INDEX%(public_id)'", Integer.class, t), "índice único em " + t);
        }
        // lista de espera e convites do beta não ganham coluna nova: os links já enviados usam token/código
        for (String t : List.of("waitlist", "invite")) {
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                    + "WHERE table_name = ? AND column_name = 'public_id'", Integer.class, t), t);
        }
    }

    @Test
    void indiceParcialDaFilaExiste() {
        String def = jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE indexname = 'idx_job_queue'", String.class);
        assertTrue(def.contains("WHERE"), def);
    }
}
