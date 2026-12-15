package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.MeetingExportResponse;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingExportRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Histórico de envios das reuniões (issue #114): SQL do MeetingExportRepository no Postgres real. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class MeetingExportPostgresIT extends PostgresIT {

    @Autowired AppUserRepository users;
    @Autowired MeetingExportRepository exports;

    private long dono;

    @BeforeEach
    void dono() {
        dono = users.save(new AppUser("envios@teste.dev")).getId();
    }

    private long reuniao() {
        return jdbc.queryForObject("""
                INSERT INTO meeting (owner_id, title, status, duration_s) VALUES (?, 'R', 'DONE', 600) RETURNING id""",
                Long.class, dono);
    }

    @Test
    void recordEFindByMeetingDevolvemOMaisNovoPrimeiroERespeitamOLimite() {
        long r = reuniao();
        long outra = reuniao();
        exports.record(dono, r, "NOTION", "RESUMO", "pagina-1", 1, "https://notion.so/p1");
        exports.record(dono, r, "TRELLO", "TAREFAS", "lista-1", 3, null);
        exports.record(dono, r, "SLACK", "RESUMO", "canal-1", 1, "https://slack.com/x");
        exports.record(dono, outra, "SLACK", "RESUMO", "canal-1", 1, null);

        List<MeetingExportResponse> todos = exports.findByMeeting(r, 10);
        assertEquals(List.of("SLACK", "TRELLO", "NOTION"), todos.stream().map(MeetingExportResponse::tipo).toList());
        MeetingExportResponse trello = todos.get(1);
        assertEquals("TAREFAS", trello.conteudo());
        assertEquals(3, trello.createdCount());
        assertNull(trello.url());
        assertNotNull(trello.createdAt());

        assertEquals(List.of("SLACK", "TRELLO"),
                exports.findByMeeting(r, 2).stream().map(MeetingExportResponse::tipo).toList());
        assertEquals(1, exports.findByMeeting(outra, 10).size());
        assertTrue(exports.findByMeeting(reuniao(), 10).isEmpty());
    }

    @Test
    void alreadySentSoComMesmoServicoConteudoEDestino() {
        long r = reuniao();
        exports.record(dono, r, "NOTION", "RESUMO", "pagina-1", 1, null);

        assertTrue(exports.alreadySent(r, "NOTION", "RESUMO", "pagina-1"));
        assertFalse(exports.alreadySent(r, "SLACK", "RESUMO", "pagina-1"));
        assertFalse(exports.alreadySent(r, "NOTION", "TAREFAS", "pagina-1"));
        assertFalse(exports.alreadySent(r, "NOTION", "RESUMO", "pagina-2"));
        assertFalse(exports.alreadySent(reuniao(), "NOTION", "RESUMO", "pagina-1"));
    }
}
