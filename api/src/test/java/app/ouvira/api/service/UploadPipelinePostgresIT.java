package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Job;
import app.ouvira.api.repository.AppUserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Fluxo completo no Postgres real: upload pela API → job na fila → worker → pipeline com fornecedores
 * falsos → reunião DONE, resultado gravado e áudio guardado com prazo.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
class UploadPipelinePostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;
    @Autowired JobWorker worker;

    @Test
    void uploadViraJobEPipelineChegaADone() throws Exception {
        AppUser user = users.save(new AppUser("pipeline@teste.dev"));
        String bearer = "Bearer " + jwt.issue(user);
        MockMultipartFile audio = new MockMultipartFile(
                "file", "daily-segunda.mp3", "audio/mpeg", new byte[] {'I', 'D', '3', 3, 0, 0, 0, 0, 0, 0});

        // 1. upload
        String body = mvc.perform(multipart("/api/meetings").file(audio)
                        .param("title", "Daily de segunda").param("type", "daily")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.queuePosition").value(1))
                .andReturn().getResponse().getContentAsString();
        // a API devolve o id público (#161); aqui o teste precisa da chave interna
        String publicId = json.readTree(body).get("id").asText();
        long meetingId = jdbc.queryForObject("SELECT id FROM meeting WHERE public_id = ?::uuid", Long.class, publicId);

        Map<String, Object> job = jdbc.queryForMap(
                "SELECT id, status, audio_path, audio_seconds FROM job WHERE meeting_id = ?", meetingId);
        assertEquals(Job.QUEUED, job.get("status"));
        String audioKey = (String) job.get("audio_path");
        assertNotNull(audioKey);
        assertTrue(Files.exists(AUDIO_DIR.resolve(audioKey)), "o áudio fica guardado enquanto espera");
        assertEquals(90, job.get("audio_seconds"), "duração medida no upload (conversor falso: 90 s)");

        // 2. worker pega o job e roda o pipeline (mesmo caminho do @Scheduled)
        Job claimed = worker.claim().orElseThrow();
        assertEquals(((Number) job.get("id")).longValue(), claimed.getId());
        worker.process(claimed);

        // 3. resultado no banco
        assertEquals("DONE", jdbc.queryForObject("SELECT status FROM meeting WHERE id = ?", String.class, meetingId));
        assertEquals(100, jdbc.queryForObject("SELECT progress FROM meeting WHERE id = ?", Integer.class, meetingId));
        assertEquals(90, jdbc.queryForObject("SELECT duration_s FROM meeting WHERE id = ?", Integer.class, meetingId));
        Map<String, Object> done = jdbc.queryForMap("SELECT status, audio_path, locked_at, error FROM job WHERE meeting_id = ?", meetingId);
        assertEquals(Job.DONE, done.get("status"));
        assertNull(done.get("audio_path"));
        assertNull(done.get("locked_at"));
        assertNull(done.get("error"));

        assertEquals(2, count("speaker", meetingId), "dois falantes do diarizador falso");
        assertTrue(count("segment", meetingId) >= 4, "trechos alinhados gravados");
        assertEquals(1, count("summary", meetingId));
        assertEquals(2, count("task", meetingId));
        assertEquals(2, jdbc.queryForObject(
                "SELECT jsonb_array_length(decisions_json) FROM summary WHERE meeting_id = ?", Integer.class, meetingId));

        // 4. áudio guardado na reunião com prazo de retenção (7 dias no Grátis, 1 ano nos pagos)
        Map<String, Object> kept = jdbc.queryForMap(
                "SELECT audio_path, audio_expires_at FROM meeting WHERE id = ?", meetingId);
        assertNotNull(kept.get("audio_path"), "o áudio fica guardado na conta de quem gravou");
        assertNotNull(kept.get("audio_expires_at"), "o áudio guardado tem prazo de retenção");
        assertTrue(Files.exists(AUDIO_DIR.resolve((String) kept.get("audio_path"))), "o arquivo guardado existe");

        // 5. uso do mês somado
        assertEquals(90, jdbc.queryForObject(
                "SELECT monthly_seconds_used FROM app_user WHERE id = ?", Integer.class, user.getId()));

        // 6. a API devolve a reunião pronta para o dono
        String detail = mvc.perform(get("/api/meetings/" + publicId).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andReturn().getResponse().getContentAsString();
        JsonNode tree = json.readTree(detail);
        assertEquals(2, tree.get("speakers").size());
        assertEquals(2, tree.get("tasks").size());

        // e a fila ficou vazia
        assertTrue(worker.claim().isEmpty());
    }

    @Test
    void outroUsuarioNaoVeAReuniao() throws Exception {
        AppUser dono = users.save(new AppUser("dono@teste.dev"));
        AppUser outro = users.save(new AppUser("outro@teste.dev"));
        long meetingId = novaReuniaoNaFila(dono.getId(), "x.mp3");

        String publicId = jdbc.queryForObject("SELECT public_id::text FROM meeting WHERE id = ?", String.class, meetingId);
        mvc.perform(get("/api/meetings/" + publicId).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.issue(outro)))
                .andExpect(status().isNotFound());
    }

    private int count(String table, long meetingId) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE meeting_id = ?", Integer.class, meetingId);
    }
}
