package app.ouvira.api.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** GET /api/admin/waitlist de ponta a ponta: ordem, marca da equipe, estado do convite, páginas e 403. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
@TestPropertySource(properties = "ouvira.admin.emails=davi@x.com")
class AdminWaitlistHttpPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;

    @BeforeEach
    void limparLista() {
        jdbc.update("DELETE FROM invite");
        jdbc.update("DELETE FROM waitlist");
    }

    private long inscricao(String email, String quando, String source) {
        return jdbc.queryForObject("""
                INSERT INTO waitlist (email, created_at, confirm_token, source)
                VALUES (?, ?::timestamptz, md5(random()::text), ?) RETURNING id
                """, Long.class, email, quando, source);
    }

    private void convite(long waitlistId, String email, String expira, boolean usado, boolean revogado) {
        jdbc.update("""
                INSERT INTO invite (waitlist_id, email, code_hash, expires_at, used_at, revoked_at)
                VALUES (?, ?, md5(random()::text), ?::timestamptz,
                        CASE WHEN ? THEN now() END, CASE WHEN ? THEN now() END)
                """, waitlistId, email, expira, usado, revogado);
    }

    @Test
    void adminVeAListaMaisRecentesPrimeiro() throws Exception {
        String admin = "Bearer " + jwt.issue(users.save(new AppUser("davi@x.com")));
        inscricao("davi+teste@x.com", "2026-12-15T11:00:00Z", "hero");
        long ana = inscricao("ana@y.com", "2026-12-15T11:30:00Z", "linkedin");
        long bia = inscricao("bia@z.com", "2026-12-15T11:45:00Z", null);
        long caio = inscricao("caio@w.com", "2026-12-15T11:50:00Z", "hero");
        convite(ana, "ana@y.com", "2999-01-01T00:00:00Z", false, false);
        convite(bia, "bia@z.com", "2000-01-01T00:00:00Z", false, false);
        convite(caio, "caio@w.com", "2999-01-01T00:00:00Z", true, false);

        mvc.perform(get("/api/admin/waitlist").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.entries.length()").value(4))
                .andExpect(jsonPath("$.entries[0].email").value("caio@w.com"))
                .andExpect(jsonPath("$.entries[0].inviteStatus").value("USED"))
                .andExpect(jsonPath("$.entries[1].inviteStatus").value("EXPIRED"))
                .andExpect(jsonPath("$.entries[1].source").doesNotExist())
                .andExpect(jsonPath("$.entries[2].email").value("ana@y.com"))
                .andExpect(jsonPath("$.entries[2].inviteStatus").value("PENDING"))
                .andExpect(jsonPath("$.entries[2].team").value(false))
                .andExpect(jsonPath("$.entries[2].createdAt").value("2026-12-15T11:30:00Z"))
                .andExpect(jsonPath("$.entries[3].email").value("davi+teste@x.com"))
                .andExpect(jsonPath("$.entries[3].team").value(true))
                .andExpect(jsonPath("$.entries[3].inviteStatus").doesNotExist());

        mvc.perform(get("/api/admin/waitlist").param("limit", "2").param("offset", "2")
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.entries.length()").value(2))
                .andExpect(jsonPath("$.entries[0].email").value("ana@y.com"));
    }

    @Test
    void quemNaoEAdminNaoVeALista() throws Exception {
        inscricao("ana@y.com", "2026-12-15T11:30:00Z", "hero");
        String ana = "Bearer " + jwt.issue(users.save(new AppUser("ana@y.com")));
        mvc.perform(get("/api/admin/waitlist").header(HttpHeaders.AUTHORIZATION, ana))
                .andExpect(status().isForbidden());
    }
}
