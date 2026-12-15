package app.ouvira.api.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * GET /api/admin/metrics de ponta a ponta (segurança, SQL e JSON) com dados parecidos com os de produção:
 * cota da Groq já usada, reuniões da extensão, jobs prontos e com erro, nenhum job na fila e feedback sem nota.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
@TestPropertySource(properties = "ouvira.admin.emails=admin@ouvira.app")
class AdminMetricsHttpPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;

    @Test
    void metricasRespondemComDadosDeProducao() throws Exception {
        String admin = "Bearer " + jwt.issue(users.save(new AppUser("admin@ouvira.app")));
        long ana = novoUsuario("ana@x.com");
        long pronta = novaReuniaoNaFila(ana, "a.wav");
        jdbc.update("UPDATE meeting SET status = 'DONE', duration_s = 1800, source = 'extensao' WHERE id = ?", pronta);
        jdbc.update("UPDATE job SET status = 'DONE', updated_at = now() WHERE meeting_id = ?", pronta);
        long falha = novaReuniaoNaFila(ana, "b.wav");
        jdbc.update("UPDATE meeting SET status = 'FAILED', error_code = NULL WHERE id = ?", falha);
        jdbc.update("UPDATE job SET status = 'FAILED' WHERE meeting_id = ?", falha);
        jdbc.update("INSERT INTO feedback (user_id, text, rating) VALUES (?, 'sem nota', NULL)", ana);
        for (String kind : new String[] {"STT", "LLM"}) {
            jdbc.update("INSERT INTO groq_usage (kind, period, window_start, audio_seconds, requests, tokens, remaining_requests, remaining_tokens)"
                    + " VALUES (?, 'HOUR', date_trunc('hour', now()), 900, 12, 4000, 100, 5000)", kind);
            jdbc.update("INSERT INTO groq_usage (kind, period, window_start, audio_seconds, requests, tokens, remaining_requests, remaining_tokens)"
                    + " VALUES (?, 'DAY', date_trunc('day', now()), 3600, 40, 90000, NULL, NULL)", kind);
        }

        mvc.perform(get("/api/admin/metrics").param("days", "7").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetings.created").value(2))
                .andExpect(jsonPath("$.daily.length()").value(7))
                // sem job na fila e sem nota: era aqui que dava 500 (#97)
                .andExpect(jsonPath("$.processing.queuedJobs").value(0))
                .andExpect(jsonPath("$.processing.oldestQueuedSeconds").doesNotExist())
                .andExpect(jsonPath("$.feedback.count").value(1))
                .andExpect(jsonPath("$.feedback.avgRating").doesNotExist());
    }

    @Test
    void meDizQuemEAdminParaOMenuMostrarOPainel() throws Exception {
        String admin = "Bearer " + jwt.issue(users.save(new AppUser("Admin@Ouvira.app")));
        String ana = "Bearer " + jwt.issue(users.save(new AppUser("ana@x.com")));

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(true));
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(false));
        mvc.perform(get("/api/admin/metrics").header(HttpHeaders.AUTHORIZATION, ana))
                .andExpect(status().isForbidden());
    }
}
