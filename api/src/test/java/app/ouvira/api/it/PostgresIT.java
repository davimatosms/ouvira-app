package app.ouvira.api.it;

import app.ouvira.api.config.security.TokenVersions;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base dos testes de integração contra um Postgres de verdade (com pgvector).
 *
 * <p>Só rodam com {@code OUVIRA_IT=true} e o banco em {@code DB_URL}/{@code DB_USER}/{@code DB_PASSWORD}
 * (no CI, o service container do GitHub Actions). Sem isso, {@code ./mvnw verify} pula estes testes.
 * Cada subclasse precisa de {@code @EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")}
 * (a anotação do JUnit não é herdada).
 * Os fornecedores são os falsos de {@code FakeProvidersConfig}: nenhuma chave da Groq é usada.
 */
@SpringBootTest(properties = {
        // src/test/resources/application.yml esconde o principal: o banco vem daqui
        "spring.datasource.url=${DB_URL}",
        "spring.datasource.username=${DB_USER}",
        "spring.datasource.password=${DB_PASSWORD}",
        "spring.jpa.open-in-view=false",
        "ouvira.worker.enabled=false",          // o teste chama o worker na mão
        // o agendador de webhooks fica ligado nos contextos em cache de outras classes e mexe na fila
        // enquanto WebhookDeliveryPostgresIT roda (issue #131); quem precisa chama o serviço na mão
        "ouvira.webhooks.enabled=false",
        "ouvira.groq.api-key=",                 // garante fornecedores falsos
        "ouvira.audio.ffmpeg-enabled=false",
        "ouvira.diarization.enabled=false",
        "spring.mail.host=",
        "spring.jpa.hibernate.ddl-auto=validate" // entidades batem com o schema das migrations
})
public abstract class PostgresIT {

    protected static final Path AUDIO_DIR;

    static {
        try {
            AUDIO_DIR = Files.createTempDirectory("ouvira-it-audio-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("ouvira.storage.dir", AUDIO_DIR::toString);
    }

    @Autowired
    protected JdbcTemplate jdbc;

    /** Cada teste começa com as tabelas de dados vazias (o schema fica). */
    @BeforeEach
    protected void limparDados() {
        // CASCADE limpa tudo que referencia app_user (meeting, job, speaker, segment, summary, task...).
        jdbc.execute("TRUNCATE app_user, groq_usage, groq_turbo_usage RESTART IDENTITY CASCADE");
    }

    @Autowired
    private TokenVersions tokenVersions;

    /** O TRUNCATE reinicia os ids: a versão de sessão guardada de um usuário antigo não pode valer para o novo (#174). */
    @BeforeEach
    void esquecerSessoes() {
        tokenVersions.clear();
    }

    protected long novoUsuario(String email) {
        return jdbc.queryForObject("INSERT INTO app_user (email) VALUES (?) RETURNING id", Long.class, email);
    }

    protected long novaReuniaoNaFila(long userId, String audio) {
        long meetingId = jdbc.queryForObject(
                "INSERT INTO meeting (owner_id, title) VALUES (?, 'Reunião de teste') RETURNING id", Long.class, userId);
        jdbc.update("INSERT INTO job (meeting_id, audio_path, audio_seconds) VALUES (?, ?, 90)", meetingId, audio);
        return meetingId;
    }
}
