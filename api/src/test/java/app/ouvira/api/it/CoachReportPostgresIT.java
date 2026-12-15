package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.CoachReportRepository;
import app.ouvira.api.repository.CoachReportRepository.WeekRow;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Cache e agregação semanal do coach (issue #114): SQL do CoachReportRepository no Postgres real. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class CoachReportPostgresIT extends PostgresIT {

    private static final int V = 7;

    @Autowired AppUserRepository users;
    @Autowired CoachReportRepository reports;

    private long dono;

    @BeforeEach
    void dono() {
        dono = users.save(new AppUser("coach@teste.dev")).getId();
    }

    private long reuniao(String quando, String... nomes) {
        long id = jdbc.queryForObject("""
                INSERT INTO meeting (owner_id, title, status, duration_s, created_at)
                VALUES (?, 'R', 'DONE', 600, CAST(? AS timestamptz)) RETURNING id""", Long.class, dono, quando);
        for (int i = 0; i < nomes.length; i++) {
            jdbc.update("INSERT INTO speaker (meeting_id, label, display_name) VALUES (?, ?, ?)",
                    id, "SPEAKER_0" + i, nomes[i]);
        }
        return id;
    }

    private static String fala(String speaker, double wpm, int engajamento) {
        return "{\"speaker\":\"" + speaker + "\",\"wordsPerMinute\":" + wpm + ",\"fillersPerMinute\":1,"
                + "\"longestMonologueSec\":30,\"interruptionsMade\":2,\"engagement\":{\"score\":" + engajamento + "}}";
    }

    private List<WeekRow> semanas(List<String> exatos, List<String> primeiros) {
        return reports.weekly(dono, OffsetDateTime.parse("2026-11-01T00:00:00-03:00"), V, exatos, primeiros);
    }

    @Test
    void saveDuasVezesAtualizaEFindDevolveVersaoEJson() {
        long r = reuniao("2026-12-10T12:00:00-03:00", "Ana");
        assertTrue(reports.find(r).isEmpty());

        reports.save(r, 1, "[{\"speaker\":\"SPEAKER_00\"}]");
        reports.save(r, 2, "[{\"speaker\":\"SPEAKER_01\"}]");

        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM coach_report WHERE meeting_id = ?", Integer.class, r));
        var cached = reports.find(r).orElseThrow();
        assertEquals(2, cached.version());
        assertEquals("[{\"speaker\": \"SPEAKER_01\"}]", cached.json()); // jsonb normaliza os espaços
    }

    @Test
    void weeklyAgrupaPorSegundaNoFusoDeSaoPaulo() {
        String rel = "[" + fala("SPEAKER_00", 100, 50) + "]";
        // domingo 23:30 em São Paulo já é segunda em UTC: tem que cair na semana de 07/12
        reports.save(reuniao("2026-12-13T23:30:00-03:00", "Ana"), V, rel);
        reports.save(reuniao("2026-12-14T01:00:00-03:00", "Ana"), V, rel);

        List<WeekRow> rows = semanas(List.of("ana"), List.of("ana"));
        assertEquals(List.of(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 14)),
                rows.stream().map(WeekRow::weekStart).toList());
        assertEquals(1, rows.get(0).meetings());
        assertEquals(1, rows.get(1).meetings());
    }

    @Test
    void weeklyIdentificaPorNomeExatoOuPrimeiroNome() {
        String rel = "[" + fala("SPEAKER_00", 100, 80) + "," + fala("SPEAKER_01", 200, 20) + "]";
        reports.save(reuniao("2026-12-08T10:00:00-03:00", "Ana Souza", "Bia"), V, rel);  // nome exato
        reports.save(reuniao("2026-12-09T10:00:00-03:00", "ana", "Bia"), V, rel);        // primeiro nome sozinho
        reports.save(reuniao("2026-12-10T10:00:00-03:00", "Ana Paula", "Bia"), V, rel);  // outra Ana: ninguém

        WeekRow w = semanas(List.of("ana souza"), List.of("ana")).get(0);
        assertEquals(3, w.meetings());
        assertEquals(2, w.identified());
        // duas reuniões só com a Ana (100) e uma com os dois falantes (100 e 200)
        assertEquals(125.0, w.wordsPerMinute(), 0.01);
        assertEquals(65.0, w.engagement(), 0.01);
    }

    @Test
    void weeklyCamposAusentesNoJsonViramNulo() {
        reports.save(reuniao("2026-12-08T10:00:00-03:00", "Ana"), V, "[{\"speaker\":\"SPEAKER_00\"}]");

        WeekRow w = semanas(List.of("ana"), List.of("ana")).get(0);
        assertEquals(1, w.meetings());
        assertEquals(1, w.identified());
        assertNull(w.wordsPerMinute());
        assertNull(w.fillersPerMinute());
        assertNull(w.longestMonologueSec());
        assertNull(w.interruptionsMade());
        assertNull(w.engagement());
        assertNull(w.sentiment()); // sem resumo, sem sentimento
    }

    @Test
    void weeklyIgnoraOutraVersaoEReuniaoNaoPronta() {
        String rel = "[" + fala("SPEAKER_00", 100, 50) + "]";
        reports.save(reuniao("2026-12-08T10:00:00-03:00", "Ana"), V - 1, rel);
        long processando = reuniao("2026-12-08T11:00:00-03:00", "Ana");
        jdbc.update("UPDATE meeting SET status = 'PROCESSING' WHERE id = ?", processando);
        reports.save(processando, V, rel);

        assertTrue(semanas(List.of("ana"), List.of("ana")).isEmpty());
    }
}
