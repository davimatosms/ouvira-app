package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Perguntar no Postgres real (pgvector + tsvector): indexação, busca híbrida e isolamento entre usuários. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
class AskPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;
    @Autowired ChunkIndexer indexer;

    private long reuniao(long userId, String titulo, String fala) {
        long meetingId = jdbc.queryForObject(
                "INSERT INTO meeting (owner_id, title, status) VALUES (?, ?, 'DONE') RETURNING id", Long.class, userId, titulo);
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 65000, 70000, ?)", meetingId, fala);
        indexer.index(meetingId);
        return meetingId;
    }

    private String perguntar(AppUser u, String pergunta) throws Exception {
        return mvc.perform(post("/api/ask").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.issue(u))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"" + pergunta + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void citaSoReunioesDeQuemPergunta() throws Exception {
        AppUser ana = users.save(new AppUser("ana@teste.dev"));
        AppUser bia = users.save(new AppUser("bia@teste.dev"));
        long daAna = reuniao(ana.getId(), "Planejamento da Ana", "Decidimos manter o prazo de entrega em 26 de dezembro.");
        long daBia = reuniao(bia.getId(), "Contrato da Bia", "O prazo do contrato secreto da Bia é 31 de janeiro.");

        // o índice grava o dono certo
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM chunk WHERE meeting_id = ? AND owner_id = ?", Integer.class, daAna, ana.getId()));

        String paraAna = perguntar(ana, "Qual o prazo de entrega?");
        String publicaAna = jdbc.queryForObject("SELECT public_id::text FROM meeting WHERE id = ?", String.class, daAna);
        String publicaBia = jdbc.queryForObject("SELECT public_id::text FROM meeting WHERE id = ?", String.class, daBia);
        assertTrue(paraAna.contains("\"meetingId\":\"" + publicaAna + "\""), paraAna);   // id público (#161)
        assertFalse(paraAna.contains(publicaBia), paraAna);
        assertFalse(paraAna.contains("\"meetingId\":\"" + daBia + "\""), paraAna);
        assertFalse(paraAna.contains("secreto"));

        String paraBia = perguntar(bia, "Qual o prazo de entrega?");
        assertFalse(paraBia.contains(publicaAna), paraBia);
        assertFalse(paraBia.contains("26 de dezembro"));
    }

    @Test
    void quemNaoTemReuniaoNaoRecebeTrechoDeOutraPessoa() throws Exception {
        AppUser ana = users.save(new AppUser("ana@teste.dev"));
        AppUser caio = users.save(new AppUser("caio@teste.dev"));
        reuniao(ana.getId(), "Planejamento da Ana", "Decidimos manter o prazo de entrega em 26 de dezembro.");

        mvc.perform(post("/api/ask").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.issue(caio))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"Qual o prazo de entrega?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(AskService.NOT_FOUND))
                .andExpect(jsonPath("$.citations").isEmpty());
    }

    @Test
    void reindexarSubstituiEApagarReuniaoApagaOsTrechos() {
        AppUser ana = users.save(new AppUser("ana@teste.dev"));
        long id = reuniao(ana.getId(), "Daily", "Primeira versão do texto.");
        indexer.index(id);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM chunk WHERE meeting_id = ?", Integer.class, id));
        jdbc.update("DELETE FROM meeting WHERE id = ?", id);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM chunk", Integer.class));
    }
}
