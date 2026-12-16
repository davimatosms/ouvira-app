package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Compartilhar no Postgres real: criar, substituir, ler pelo token, expirar, revogar e cascata. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
class SharePostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;

    private record Fixture(long userId, long meetingId, String publicId, String bearer) {}

    private Fixture reuniaoPronta(String email) {
        AppUser user = users.save(new AppUser(email));
        long meetingId = jdbc.queryForObject("""
                INSERT INTO meeting (owner_id, title, status, duration_s) VALUES (?, 'Planejamento', 'DONE', 600)
                RETURNING id""", Long.class, user.getId());
        long spk = jdbc.queryForObject("INSERT INTO speaker (meeting_id, label, display_name) VALUES (?, 'SPEAKER_00', 'Ana') RETURNING id",
                Long.class, meetingId);
        jdbc.update("INSERT INTO segment (meeting_id, speaker_id, start_ms, end_ms, text) VALUES (?, ?, 0, 5000, 'Bom dia.')", meetingId, spk);
        jdbc.update("INSERT INTO summary (meeting_id, summary_md, decisions_json, model) VALUES (?, 'Resumo.', '[\"Entrega 26/12\"]', 'm')", meetingId);
        jdbc.update("INSERT INTO task (meeting_id, assignee_text, description) VALUES (?, 'Bruno', 'Confirmar com o cliente')", meetingId);
        String publicId = jdbc.queryForObject("SELECT public_id::text FROM meeting WHERE id = ?", String.class, meetingId);
        return new Fixture(user.getId(), meetingId, publicId, "Bearer " + jwt.issue(user));
    }

    private String criar(Fixture f, String body) throws Exception {
        String res = mvc.perform(post("/api/meetings/" + f.publicId() + "/share").header(HttpHeaders.AUTHORIZATION, f.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String url = json.readTree(res).get("url").asText();
        return url.substring(url.indexOf('#') + 1);
    }

    @Test
    void fluxoCompleto() throws Exception {
        Fixture f = reuniaoPronta("dono@teste.dev");

        String t1 = criar(f, "{\"expiresInDays\":7}");
        assertEquals(43, t1.length());
        mvc.perform(get("/api/public/share/" + t1))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.title").value("Planejamento"))
                .andExpect(jsonPath("$.speakers[0].name").value("Ana"))
                .andExpect(jsonPath("$.decisions[0]").value("Entrega 26/12"))
                .andExpect(jsonPath("$.tasks[0].owner").value("Bruno"))
                .andExpect(jsonPath("$.includeTranscript").value(false))
                .andExpect(jsonPath("$.segments").doesNotExist());

        // Substituir: token novo, o antigo morre
        String t2 = criar(f, "{\"includeTranscript\":true}");
        assertNotEquals(t1, t2);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM share_link WHERE meeting_id = ?", Integer.class, f.meetingId()));
        mvc.perform(get("/api/public/share/" + t1)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHARE_NOT_FOUND"));
        mvc.perform(get("/api/public/share/" + t2)).andExpect(status().isOk())
                .andExpect(jsonPath("$.segments[0].text").value("Bom dia."))
                .andExpect(jsonPath("$.expiresAt").doesNotExist());
        mvc.perform(get("/api/meetings/" + f.publicId() + "/share").header(HttpHeaders.AUTHORIZATION, f.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.includeTranscript").value(true));

        // Expirado: 410 no público, 404 para o dono
        jdbc.update("UPDATE share_link SET expires_at = now() - interval '1 minute' WHERE meeting_id = ?", f.meetingId());
        mvc.perform(get("/api/public/share/" + t2)).andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("SHARE_EXPIRED"));
        mvc.perform(get("/api/meetings/" + f.publicId() + "/share").header(HttpHeaders.AUTHORIZATION, f.bearer()))
                .andExpect(status().isNotFound());

        // Revogar
        mvc.perform(delete("/api/meetings/" + f.publicId() + "/share").header(HttpHeaders.AUTHORIZATION, f.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/public/share/" + t2)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHARE_NOT_FOUND"));
    }

    @Test
    void outraPessoaNaoMexeNoLink() throws Exception {
        Fixture dono = reuniaoPronta("dono2@teste.dev");
        Fixture outro = reuniaoPronta("outro@teste.dev");
        mvc.perform(post("/api/meetings/" + dono.publicId() + "/share").header(HttpHeaders.AUTHORIZATION, outro.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void apagarReuniaoMataOLink() throws Exception {
        Fixture f = reuniaoPronta("apaga@teste.dev");
        String t = criar(f, "{}");
        mvc.perform(delete("/api/meetings/" + f.publicId()).header(HttpHeaders.AUTHORIZATION, f.bearer()))
                .andExpect(status().isNoContent());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM share_link", Integer.class));
        mvc.perform(get("/api/public/share/" + t)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHARE_NOT_FOUND"));
    }

    @Test
    void excluirContaMataOLink() throws Exception {
        Fixture f = reuniaoPronta("sai@teste.dev");
        String t = criar(f, "{\"expiresInDays\":30}");
        mvc.perform(delete("/api/me").header(HttpHeaders.AUTHORIZATION, f.bearer()))
                .andExpect(status().isNoContent());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM share_link", Integer.class));
        mvc.perform(get("/api/public/share/" + t)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHARE_NOT_FOUND"));
    }

    @Test
    void indiceUnicoPorReuniao() {
        Fixture f = reuniaoPronta("unico@teste.dev");
        jdbc.update("INSERT INTO share_link (meeting_id, token) VALUES (?, 'a')", f.meetingId());
        assertThrows(Exception.class,
                () -> jdbc.update("INSERT INTO share_link (meeting_id, token) VALUES (?, 'b')", f.meetingId()));
    }
}
