package app.ouvira.api.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Sentimento estimado pelo LLM a partir do texto: da reunião ({@code tone}), de cada falante
 * ({@code speaker} = número N do "Falante N" da transcrição, a ordem em que aparecem) e de cada tópico.
 * A leitura é tolerante: o que vier torto é descartado em vez de derrubar o resumo, e resposta antiga
 * sem o campo vira {@code null}. A pontuação vai de -1 a 1 e o rótulo sai dela.
 */
@JsonDeserialize(using = MeetingSentiment.Lenient.class)
public record MeetingSentiment(Mood tone, List<SpeakerMood> speakers, List<TopicMood> topics) {

    public static final int MAX_SPEAKERS = 20;
    public static final int MAX_TOPICS = 12;

    public MeetingSentiment {
        speakers = speakers == null ? List.of() : List.copyOf(speakers);
        topics = topics == null ? List.of() : List.copyOf(topics);
    }

    public record Mood(String label, double score, String reason) {}

    public record SpeakerMood(int speaker, String label, double score, String reason) {}

    public record TopicMood(String title, String label, double score) {}

    /** "positivo" acima de 0,2, "negativo" abaixo de -0,2, senão "neutro". */
    public static String labelOf(double score) {
        return score > 0.2 ? "positivo" : score < -0.2 ? "negativo" : "neutro";
    }

    /** Lê o JSON do modelo (ou do banco) sem lançar erro; {@code null} se não sobrou nada aproveitável. */
    public static MeetingSentiment parse(JsonNode n) {
        if (n == null || !n.isObject()) return null;
        Mood tone = null;
        JsonNode t = n.get("tone");
        Double toneScore = t == null ? null : score(t.get("score"));
        if (toneScore != null) tone = new Mood(labelOf(toneScore), toneScore, text(t.get("reason"), 200));

        List<SpeakerMood> speakers = new ArrayList<>();
        Set<Integer> seen = new LinkedHashSet<>();
        JsonNode sp = n.get("speakers");
        if (sp != null && sp.isArray()) {
            for (JsonNode s : sp) {
                if (!s.isObject()) continue;
                Double sc = score(s.get("score"));
                Integer idx = integer(s.get("speaker"));
                if (sc == null || idx == null || idx < 1 || idx > MAX_SPEAKERS || !seen.add(idx)) continue;
                speakers.add(new SpeakerMood(idx, labelOf(sc), sc, text(s.get("reason"), 200)));
            }
        }

        List<TopicMood> topics = new ArrayList<>();
        JsonNode tp = n.get("topics");
        if (tp != null && tp.isArray()) {
            for (JsonNode s : tp) {
                if (!s.isObject() || topics.size() >= MAX_TOPICS) continue;
                Double sc = score(s.get("score"));
                String title = text(s.get("title"), 120);
                if (sc == null || title == null) continue;
                topics.add(new TopicMood(title, labelOf(sc), sc));
            }
        }
        if (tone == null && speakers.isEmpty() && topics.isEmpty()) return null;
        return new MeetingSentiment(tone, speakers, topics);
    }

    private static Double score(JsonNode v) {
        if (v == null || v.isNull()) return null;
        double d;
        if (v.isNumber()) {
            d = v.doubleValue();
        } else if (v.isTextual()) {
            try {
                d = Double.parseDouble(v.asText().trim().replace(',', '.'));
            } catch (NumberFormatException e) {
                return null;
            }
        } else {
            return null;
        }
        if (Double.isNaN(d) || Double.isInfinite(d)) return null;
        return Math.round(Math.max(-1, Math.min(1, d)) * 100.0) / 100.0;
    }

    private static Integer integer(JsonNode v) {
        if (v == null || v.isNull()) return null;
        if (v.isNumber()) return v.intValue();
        if (v.isTextual()) {
            String digits = v.asText().replaceAll("\\D+", "");
            if (!digits.isEmpty() && digits.length() < 4) return Integer.parseInt(digits);   // "Falante 2" -> 2
        }
        return null;
    }

    private static String text(JsonNode v, int max) {
        if (v == null || !v.isTextual()) return null;
        String s = v.asText().trim();
        if (s.isEmpty()) return null;
        return s.length() > max ? s.substring(0, max).stripTrailing() : s;
    }

    public static final class Lenient extends StdDeserializer<MeetingSentiment> {
        public Lenient() {
            super(MeetingSentiment.class);
        }

        @Override
        public MeetingSentiment deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            return parse(p.readValueAsTree());
        }
    }
}
