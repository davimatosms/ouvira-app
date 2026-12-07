package app.ouvira.api.dto;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class MeetingSentimentTest {

    ObjectMapper mapper = new ObjectMapper();

    private MeetingSummary summary(String sentimentJson) throws Exception {
        String json = "{\"summaryMd\":\"R\",\"decisions\":[],\"tasks\":[]"
                + (sentimentJson == null ? "" : ",\"sentiment\":" + sentimentJson) + "}";
        return mapper.readValue(json, MeetingSummary.class);
    }

    @Test
    void leOFormatoCompleto() throws Exception {
        MeetingSentiment s = summary("""
                {"tone":{"score":0.4,"reason":"Clima bom"},
                 "speakers":[{"speaker":1,"score":0.6,"reason":"Animada"},{"speaker":2,"score":-0.5,"reason":"Cansado"}],
                 "topics":[{"title":"Prazo","score":-0.25}]}""").sentiment();
        assertEquals("positivo", s.tone().label());
        assertEquals(2, s.speakers().size());
        assertEquals("negativo", s.speakers().get(1).label());
        assertEquals("negativo", s.topics().get(0).label());
    }

    @Test
    void respostaAntigaSemOCampoContinuaValida() throws Exception {
        assertNull(summary(null).sentiment());
        assertNull(summary("null").sentiment());
    }

    @Test
    void lixoNaoDerrubaOResumo() throws Exception {
        assertNull(summary("\"muito feliz\"").sentiment());
        assertNull(summary("[1,2]").sentiment());
        assertNull(summary("{\"tone\":\"ok\",\"speakers\":\"x\",\"topics\":5}").sentiment());
    }

    @Test
    void limitaNotaCorrigeTextoEIgnoraItensRuins() throws Exception {
        MeetingSentiment s = summary("""
                {"tone":{"score":"1,7","reason":"  "},
                 "speakers":[{"speaker":"Falante 2","score":-3},{"speaker":2,"score":0.1},{"speaker":0,"score":0.1},
                             {"speaker":1,"score":"nada"},"x",{"speaker":3}],
                 "topics":[{"title":"","score":0.2},{"title":"Ok","score":0},{"score":1}]}""").sentiment();
        assertEquals(1.0, s.tone().score());
        assertNull(s.tone().reason());
        assertEquals(1, s.speakers().size());          // só o "Falante 2" (duplicata, 0, texto e vazio caem)
        assertEquals(2, s.speakers().get(0).speaker());
        assertEquals(-1.0, s.speakers().get(0).score());
        assertEquals(1, s.topics().size());
        assertEquals("neutro", s.topics().get(0).label());
    }

    @Test
    void jsonDeIdaEVoltaPreservaOQueFoiGuardado() throws Exception {
        MeetingSentiment original = new MeetingSentiment(new MeetingSentiment.Mood("neutro", 0.1, "Calmo"),
                java.util.List.of(new MeetingSentiment.SpeakerMood(1, "positivo", 0.5, "Ok")), java.util.List.of());
        MeetingSentiment lido = mapper.readValue(mapper.writeValueAsString(original), MeetingSentiment.class);
        assertEquals(original, lido);
    }

    @Test
    void rotulosPelasFaixas() {
        assertEquals("positivo", MeetingSentiment.labelOf(0.21));
        assertEquals("neutro", MeetingSentiment.labelOf(0.2));
        assertEquals("neutro", MeetingSentiment.labelOf(-0.2));
        assertEquals("negativo", MeetingSentiment.labelOf(-0.21));
    }
}
