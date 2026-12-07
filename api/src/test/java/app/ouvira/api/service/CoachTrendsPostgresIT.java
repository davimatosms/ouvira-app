package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.CoachReportRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Coaching Trends no Postgres real: agregação por semana, identificação da pessoa e sentimento. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class CoachTrendsPostgresIT extends PostgresIT {

    @Autowired AppUserRepository users;
    @Autowired CoachService coach;

    private static String stats(String speaker, double wpm, double fillers, double mono, int made, int engagement) {
        return "{\"speaker\":\"" + speaker + "\",\"talkSeconds\":60,\"words\":100,\"wordsPerMinute\":" + wpm
                + ",\"fillers\":[],\"fillerTotal\":0,\"fillersPerMinute\":" + fillers + ",\"longestMonologueSec\":" + mono
                + ",\"interruptionsMade\":" + made + ",\"interruptionsReceived\":0,\"engagement\":{\"score\":" + engagement
                + ",\"questions\":1,\"turns\":3,\"acknowledgments\":0,\"avgResponseSec\":1.0,\"talkShare\":0.5,\"reasons\":[]}}";
    }

    private long reuniao(long ownerId, OffsetDateTime quando, String nomeA, String sentimentJson, String reportJson) {
        long id = jdbc.queryForObject("""
                INSERT INTO meeting (owner_id, title, status, duration_s, created_at) VALUES (?, 'R', 'DONE', 600, ?)
                RETURNING id""", Long.class, ownerId, quando);
        jdbc.update("INSERT INTO speaker (meeting_id, label, display_name) VALUES (?, 'SPEAKER_00', ?)", id, nomeA);
        jdbc.update("INSERT INTO speaker (meeting_id, label, display_name) VALUES (?, 'SPEAKER_01', 'Bia')", id);
        jdbc.update("INSERT INTO summary (meeting_id, summary_md, sentiment_json, model) VALUES (?, 'r', cast(? as jsonb), 'm')",
                id, sentimentJson);
        jdbc.update("INSERT INTO coach_report (meeting_id, version, report_json) VALUES (?, ?, cast(? as jsonb))",
                id, SpeechCoach.VERSION, reportJson);
        return id;
    }

    @Test
    void agregaPorSemanaComOFalanteDoUsuarioEMediaGeralQuandoNaoAchou() {
        AppUser ana = new AppUser("ana@teste.dev");
        ana.setName("Ana Souza");
        ana = users.save(ana);
        OffsetDateTime agora = OffsetDateTime.now();
        String sent = "{\"tone\":{\"label\":\"neutro\",\"score\":0.1},\"speakers\":["
                + "{\"speaker\":1,\"label\":\"positivo\",\"score\":0.8},{\"speaker\":2,\"label\":\"negativo\",\"score\":-0.6}]}";
        String relatorio = "[" + stats("SPEAKER_00", 120, 2, 30, 1, 80) + "," + stats("SPEAKER_01", 200, 6, 90, 5, 40) + "]";

        // Esta semana: Ana aparece (so a linha dela vale). Duas semanas atras: ninguem se chama Ana.
        reuniao(ana.getId(), agora, "Ana", sent, relatorio);
        reuniao(ana.getId(), agora.minusWeeks(2), "Pessoa A", sent, relatorio);

        var resp = coach.weeklyTrends(ana.getId(), 4);

        assertEquals(4, resp.series().size());
        var atual = resp.series().get(3);
        assertEquals(1, atual.meetings());
        assertEquals(1, atual.identified());
        assertEquals(120.0, atual.wordsPerMinute(), 0.01);
        assertEquals(80.0, atual.engagement(), 0.01);
        assertEquals(0.8, atual.sentiment(), 0.01);

        var duasAntes = resp.series().get(1);
        assertEquals(1, duasAntes.meetings());
        assertEquals(0, duasAntes.identified());
        assertEquals(160.0, duasAntes.wordsPerMinute(), 0.01);     // média dos dois falantes
        assertEquals(60.0, duasAntes.engagement(), 0.01);
        assertEquals(0.1, duasAntes.sentiment(), 0.01);            // sem identificar: clima da reunião

        assertEquals(0, resp.series().get(0).meetings());          // semana sem reunião
        assertNull(resp.series().get(0).wordsPerMinute());
    }

    @Test
    void ignoraReunioesDeOutraPessoaERelatorioDeVersaoAntiga() {
        AppUser a = users.save(new AppUser("a@teste.dev"));
        AppUser b = users.save(new AppUser("b@teste.dev"));
        reuniao(b.getId(), OffsetDateTime.now(), "Bia", "{}", "[" + stats("SPEAKER_00", 100, 1, 10, 0, 50) + "]");

        assertEquals(0, coach.weeklyTrends(a.getId(), 2).series().stream().mapToInt(w -> w.meetings()).sum());

        jdbc.update("UPDATE coach_report SET version = 0");
        List<CoachReportRepository.WeekRow> rows = new CoachReportRepository(jdbc).weekly(
                b.getId(), OffsetDateTime.now().minusWeeks(2), SpeechCoach.VERSION, List.of("bia"), List.of("bia"));
        assertTrue(rows.isEmpty());
    }
}
