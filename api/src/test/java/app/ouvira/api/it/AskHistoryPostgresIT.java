package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.service.MeetingService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Apagar uma reunião tira do histórico do Perguntar as perguntas que citam ela, e só elas. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class AskHistoryPostgresIT extends PostgresIT {

    @Autowired MeetingService meetings;

    private void pergunta(long userId, String q, String citationsJson) {
        jdbc.update("INSERT INTO ask_history (user_id, question, answer, citations_json) VALUES (?, ?, 'r', ?::jsonb)",
                userId, q, citationsJson);
    }

    private List<String> perguntas(long userId) {
        return jdbc.queryForList("SELECT question FROM ask_history WHERE user_id = ? ORDER BY id", String.class, userId);
    }

    @Test
    void apagarReuniaoApagaAsPerguntasQueCitamEla() {
        long ana = novoUsuario("ana@x.com");
        long apagada = novaReuniaoNaFila(ana, "a.wav");
        long outra = novaReuniaoNaFila(ana, "b.wav");
        pergunta(ana, "cita a apagada", "[{\"meetingId\":\"" + apagada + "\",\"meetingTitle\":\"t\",\"startSec\":3,\"quote\":\"segredo\"}]");
        pergunta(ana, "cita as duas", "[{\"meetingId\":\"" + outra + "\"},{\"meetingId\":\"" + apagada + "\"}]");
        pergunta(ana, "cita só a outra", "[{\"meetingId\":\"" + outra + "\",\"quote\":\"fica\"}]");
        pergunta(ana, "sem citação", "[]");

        meetings.delete(ana, apagada);

        assertEquals(List.of("cita só a outra", "sem citação"), perguntas(ana));
    }

    @Test
    void naoMexeNoHistoricoDeOutraPessoa() {
        long ana = novoUsuario("ana@x.com");
        long bia = novoUsuario("bia@x.com");
        long reuniao = novaReuniaoNaFila(ana, "a.wav");
        pergunta(bia, "da bia", "[{\"meetingId\":\"" + reuniao + "\"}]");

        meetings.delete(ana, reuniao);

        assertEquals(List.of("da bia"), perguntas(bia));
    }
}
