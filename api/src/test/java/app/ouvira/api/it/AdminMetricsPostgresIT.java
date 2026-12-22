package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.AdminMetricsResponse;
import app.ouvira.api.repository.AdminMetricsRepository;
import app.ouvira.api.service.AdminMetricsService;
import java.time.OffsetDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Métricas do admin contra o Postgres real: confere se o SQL bate com o schema das migrations. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class AdminMetricsPostgresIT extends PostgresIT {

    @Autowired AdminMetricsService service;
    @Autowired AdminMetricsRepository repo;

    @Test
    void listaDeEsperaSeparaOsCadastrosDaEquipe() {
        jdbc.update("DELETE FROM waitlist");
        assertEquals(new AdminMetricsRepository.WaitlistCounts(0, 0, null), repo.waitlist(Set.of("davi@x.com")));

        jdbc.update("INSERT INTO waitlist (email, confirm_token, created_at) VALUES ('davi@x.com', 't1', '2026-12-15T11:00:00Z')");
        jdbc.update("INSERT INTO waitlist (email, confirm_token, created_at) VALUES ('davi+teste@x.com', 't2', '2026-12-15T12:00:00Z')");
        jdbc.update("INSERT INTO waitlist (email, confirm_token, created_at) VALUES ('ana@y.com', 't3', '2026-12-15T11:30:00Z')");
        jdbc.update("INSERT INTO waitlist (email, confirm_token, created_at) VALUES ('bia@z.com', 't4', '2026-12-15T11:45:00Z')");

        var w = repo.waitlist(Set.of("davi@x.com"));
        assertEquals(4, w.total());
        assertEquals(2, w.external());
        assertEquals(OffsetDateTime.parse("2026-12-15T11:45:00Z").toInstant(), w.lastExternalAt().toInstant());

        var semAdmins = repo.waitlist(Set.of());
        assertEquals(4, semAdmins.external());
        assertNotNull(service.metrics(7).waitlist());
    }

    @Test
    void agregaReunioesFilaEFeedback() {
        long ana = novoUsuario("ana@x.com");
        long bia = novoUsuario("bia@x.com");
        long pronta = novaReuniaoNaFila(ana, "a.wav");
        jdbc.update("UPDATE meeting SET status = 'DONE', duration_s = 600 WHERE id = ?", pronta);
        jdbc.update("UPDATE job SET status = 'DONE', created_at = now() - interval '2 minutes', updated_at = now() WHERE meeting_id = ?", pronta);
        long falha = novaReuniaoNaFila(bia, "b.wav");
        jdbc.update("UPDATE meeting SET status = 'FAILED', error_code = 'AUDIO_INVALID' WHERE id = ?", falha);
        jdbc.update("UPDATE job SET status = 'FAILED' WHERE meeting_id = ?", falha);
        novaReuniaoNaFila(ana, "c.wav");
        jdbc.update("INSERT INTO feedback (user_id, rating, context) VALUES (?, 4, '/app/agenda/')", ana);
        jdbc.update("INSERT INTO feedback (user_id, text, context) VALUES (?, 'x', 'extensao 0.3.0 · meet'), (?, 'y', 'extensao 0.2.0 · teams')", ana, ana);
        jdbc.update("INSERT INTO feedback (user_id, rating, context, created_at) VALUES (?, 1, '/app/agenda/', now() - interval '30 days')", ana);
        jdbc.update("INSERT INTO feedback (user_id, text, rating) VALUES (?, 'ótimo', 5)", bia);

        AdminMetricsResponse r = service.metrics(7);

        assertEquals(2, r.users().total());
        assertEquals(2, r.users().activeInWindow());
        assertEquals(3, r.meetings().created());
        assertEquals(1L, r.meetings().byStatus().get("DONE"));
        assertEquals(1L, r.meetings().failuresByErrorCode().get("AUDIO_INVALID"));
        assertEquals(0.5, r.meetings().successRate());
        assertEquals(1, r.processing().queuedJobs());
        assertNotNull(r.processing().oldestQueuedSeconds());
        assertEquals(120.0, r.processing().p50Seconds(), 1.0);
        assertEquals(10.0, r.usage().audioMinutes());
        assertEquals(4, r.feedback().count());
        assertEquals(4.5, r.feedback().avgRating());
        assertEquals(java.util.List.of(new AdminMetricsResponse.FeedbackByContext("extensao", 2, null),
                new AdminMetricsResponse.FeedbackByContext("/app/agenda/", 1, 4.0),
                new AdminMetricsResponse.FeedbackByContext(null, 1, 5.0)), r.feedback().byContext());
        assertEquals(7, r.daily().size());
        assertEquals(3, r.daily().get(6).meetingsCreated());
    }
}
