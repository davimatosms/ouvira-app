package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.ChunkRepository;
import app.ouvira.api.repository.JobQueueRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Quais reuniões o backfill do Perguntar escolhe, no Postgres real. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class ChunkBackfillPostgresIT extends PostgresIT {

    @Autowired AppUserRepository users;
    @Autowired ChunkRepository chunks;
    @Autowired JobQueueRepository jobs;

    private long reuniao(long owner, String status, boolean comFala, String modeloDoTrecho) {
        long id = jdbc.queryForObject(
                "INSERT INTO meeting (owner_id, title, status) VALUES (?, 'r', ?) RETURNING id", Long.class, owner, status);
        if (comFala) jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 0, 1000, 'oi')", id);
        if (modeloDoTrecho != null) {
            jdbc.update("INSERT INTO chunk (meeting_id, owner_id, start_ms, end_ms, text, embedding_model) VALUES (?, ?, 0, 1000, 'oi', ?)",
                    id, owner, modeloDoTrecho);
        }
        return id;
    }

    @Test
    void escolheSoProntasComFalaSemTrechoOuDeOutroModelo() {
        long ana = users.save(new AppUser("ana@teste.dev")).getId();
        long semTrecho = reuniao(ana, "DONE", true, null);
        long outroModelo = reuniao(ana, "DONE", true, "fake");
        reuniao(ana, "DONE", true, "e5");          // em dia
        reuniao(ana, "DONE", false, null);         // sem fala
        reuniao(ana, "PROCESSING", true, null);    // ainda processando

        assertEquals(List.of(semTrecho, outroModelo), chunks.meetingsToReindex("e5", List.of(), 10));
        assertEquals(List.of(outroModelo), chunks.meetingsToReindex("e5", List.of(semTrecho), 10));
        assertEquals(List.of(semTrecho), chunks.meetingsToReindex("e5", List.of(), 1));
    }

    @Test
    void anyProcessingSoComJobEmAndamento() {
        long u = novoUsuario("fila@exemplo.com");
        long m = novaReuniaoNaFila(u, "/tmp/a.wav");
        assertFalse(jobs.anyProcessing());
        jdbc.update("UPDATE job SET status = 'PROCESSING', locked_at = now() WHERE meeting_id = ?", m);
        assertTrue(jobs.anyProcessing());
    }
}
