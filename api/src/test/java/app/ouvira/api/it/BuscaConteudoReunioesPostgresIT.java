package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.MeetingSummaryResponse;
import app.ouvira.api.dto.TeamMeetingResponse;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.service.MeetingService;
import app.ouvira.api.service.TeamService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

/** #244: a busca da lista acha a reunião pelo resumo, decisões, tarefas e transcrição, sem passar do acesso. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class BuscaConteudoReunioesPostgresIT extends PostgresIT {

    @Autowired MeetingService meetings;
    @Autowired TeamService teams;
    @Autowired MeetingRepository repo;

    private long reuniao(long owner, String title) {
        return jdbc.queryForObject("INSERT INTO meeting (owner_id, title, status) VALUES (?, ?, 'DONE') RETURNING id",
                Long.class, owner, title);
    }

    private static List<String> titulos(List<MeetingSummaryResponse> items) {
        return items.stream().map(MeetingSummaryResponse::title).toList();
    }

    private MeetingSummaryResponse unica(long user, String q) {
        List<MeetingSummaryResponse> found = meetings.page(user, q, null, null, null).items();
        assertEquals(1, found.size(), () -> "busca " + q + ": " + titulos(found));
        return found.get(0);
    }

    @Test
    void achaPelaTranscricaoResumoDecisoesETarefas() {
        long ana = novoUsuario("ana@teste.dev");
        long fala = reuniao(ana, "Daily");
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 0, 1000, ?)",
                fala, "Então a gente fecha o Zeppelin até sexta, combinado?");
        long resumo = reuniao(ana, "Planejamento");
        jdbc.update("INSERT INTO summary (meeting_id, summary_md) VALUES (?, ?)", resumo, "O time revisou o orçamento Quasar.");
        long decisao = reuniao(ana, "Comercial");
        jdbc.update("INSERT INTO summary (meeting_id, summary_md, decisions_json) VALUES (?, ?, ?::jsonb)",
                decisao, "Sem novidades.", "[\"Adotar o plano Nimbus em janeiro\"]");
        long tarefa = reuniao(ana, "1:1");
        jdbc.update("INSERT INTO task (meeting_id, description) VALUES (?, ?)", tarefa, "Mandar a proposta Orion ao cliente");

        assertEquals("Daily", unica(ana, "zeppelin").title());
        assertEquals("Então a gente fecha o Zeppelin até sexta, combinado?", unica(ana, "zeppelin").snippet());
        assertEquals("Planejamento", unica(ana, "QUASAR").title());
        assertEquals("O time revisou o orçamento Quasar.", unica(ana, "quasar").snippet());
        assertEquals("Comercial", unica(ana, "nimbus").title());
        assertEquals("Adotar o plano Nimbus em janeiro", unica(ana, "nimbus").snippet());
        assertEquals("1:1", unica(ana, "orion").title());
        assertEquals("Mandar a proposta Orion ao cliente", unica(ana, "orion").snippet());
        // a lista sem página também busca no conteúdo
        assertEquals(List.of("Daily"), titulos(meetings.list(ana, "zeppelin", null)));
    }

    @Test
    void tituloQueBateNaoTrazSnippetEBuscaVaziaTrazTudo() {
        long ana = novoUsuario("ana@teste.dev");
        long m = reuniao(ana, "Daily do Zeppelin");
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 0, 1000, 'zeppelin de novo')", m);
        reuniao(ana, "Outra");

        assertNull(unica(ana, "zeppelin").snippet());
        List<MeetingSummaryResponse> todas = meetings.page(ana, "", null, null, null).items();
        assertEquals(2, todas.size());
        assertTrue(todas.stream().allMatch(r -> r.snippet() == null));
    }

    @Test
    void reuniaoDeOutraPessoaNaoAparece() {
        long ana = novoUsuario("ana@teste.dev");
        long bia = novoUsuario("bia@teste.dev");
        long daBia = reuniao(bia, "Da Bia");
        jdbc.update("INSERT INTO task (meeting_id, description) VALUES (?, 'Revisar o Zeppelin')", daBia);

        assertTrue(meetings.page(ana, "zeppelin", null, null, null).items().isEmpty());
        assertTrue(repo.searchReadable(ana, MeetingRepository.contains("zeppelin"), "",
                OffsetDateTime.parse("2000-01-01T00:00:00Z"), OffsetDateTime.parse("2200-01-01T00:00:00Z"),
                PageRequest.of(0, 10)).isEmpty());
    }

    @Test
    void equipeELegiveisBuscamNoConteudoDoQueFoiCompartilhado() {
        long ana = novoUsuario("ana@teste.dev");
        long bia = novoUsuario("bia@teste.dev");
        long equipe = jdbc.queryForObject("INSERT INTO team (name, owner_id) VALUES ('Produto', ?) RETURNING id", Long.class, bia);
        jdbc.update("INSERT INTO team_member (team_id, user_id, role) VALUES (?, ?, 'dono')", equipe, bia);
        jdbc.update("INSERT INTO team_member (team_id, user_id, role) VALUES (?, ?, 'membro')", equipe, ana);
        long compartilhada = reuniao(bia, "Review");
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 0, 1000, 'falamos do Zeppelin')", compartilhada);
        jdbc.update("INSERT INTO meeting_team (meeting_id, team_id, shared_by) VALUES (?, ?, ?)", compartilhada, equipe, bia);
        long privada = reuniao(bia, "Privada");
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 0, 1000, 'Zeppelin secreto')", privada);

        List<TeamMeetingResponse> daEquipe = teams.meetings(ana, equipe, "zeppelin", null);
        assertEquals(List.of("Review"), daEquipe.stream().map(TeamMeetingResponse::title).toList());
        var legiveis = repo.searchReadable(ana, MeetingRepository.contains("zeppelin"), "",
                OffsetDateTime.parse("2000-01-01T00:00:00Z"), OffsetDateTime.parse("2200-01-01T00:00:00Z"),
                PageRequest.of(0, 10));
        assertEquals(List.of(compartilhada), legiveis.stream().map(m -> m.getId()).toList());
    }

    @Test
    void porcentoESublinhadoValemComoLetras() {
        long ana = novoUsuario("ana@teste.dev");
        long m = reuniao(ana, "Metas");
        jdbc.update("INSERT INTO summary (meeting_id, summary_md) VALUES (?, 'Crescer 10% no trimestre')", m);
        reuniao(ana, "Sem nada");

        assertEquals("Metas", unica(ana, "10%").title());
        assertTrue(meetings.page(ana, "%", null, null, null).items().stream().map(MeetingSummaryResponse::title)
                .toList().equals(List.of("Metas")));
        assertTrue(meetings.page(ana, "_", null, null, null).items().isEmpty());
        assertTrue(meetings.page(ana, "!", null, null, null).items().isEmpty());
    }
}
