package app.ouvira.api.service;

import app.ouvira.api.model.BotSession;
import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.MeetingRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * A linha do tempo de quem o Meet mostrou falando, que o robô envia (#443). Vira {@link SpeakerSegment} com o
 * falante {@code "nome:<Nome>"}, para o {@link Aligner} dar nome aos trechos da transcrição.
 */
@Service
public class MeetSpeakers {

    private static final Logger log = LoggerFactory.getLogger(MeetSpeakers.class);

    /** Prefixo do falante que tem nome de verdade (vindo do Meet), para separar de "SPEAKER_00" da diarização. */
    public static final String NAMED = "nome:";

    public record Turn(String name, long startMs, long endMs) {}

    /** Limites iguais aos do robô ({@code BotInternalDtos.Speakers}). */
    static final int MAX_TURNS = 20000;
    static final int MAX_NAME = 200;
    private static final ObjectMapper PLAIN = new ObjectMapper();

    private final BotSessionRepository sessions;
    private final MeetingRepository meetings;
    private final ObjectMapper json;

    public MeetSpeakers(BotSessionRepository sessions, MeetingRepository meetings, ObjectMapper json) {
        this.sessions = sessions;
        this.meetings = meetings;
        this.json = json;
    }

    /** Limpa os trechos: sem nome vazio, fim depois do início, espaços juntados, em ordem de início. */
    public static List<Turn> clean(List<Turn> turns) {
        return turns.stream()
                .filter(t -> t != null && t.name() != null && t.startMs() >= 0 && t.endMs() > t.startMs())
                .map(t -> new Turn(t.name().strip().replaceAll("\\s+", " "), t.startMs(), t.endMs()))
                .filter(t -> !t.name().isEmpty() && t.name().length() <= MAX_NAME)
                .sorted(Comparator.comparingLong(Turn::startMs))
                .limit(MAX_TURNS)
                .toList();
    }

    /**
     * O que a extensão mandou ({@code {"turns":[{name,startMs,endMs}]}}) já limpo, como lista JSON para guardar,
     * ou null quando não veio nada aproveitável. Um JSON quebrado não impede a reunião: ela só fica sem nomes.
     */
    public static String fromClient(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            JsonNode list = PLAIN.readTree(raw).path("turns");
            if (!list.isArray()) return null;
            List<Turn> turns = new ArrayList<>();
            for (JsonNode n : list) {
                if (!n.path("name").isTextual() || !n.path("startMs").canConvertToLong() || !n.path("endMs").canConvertToLong()) continue;
                turns.add(new Turn(n.path("name").asText(), n.path("startMs").asLong(), n.path("endMs").asLong()));
                if (turns.size() > MAX_TURNS * 2) break;
            }
            List<Turn> clean = clean(turns);
            return clean.isEmpty() ? null : PLAIN.writeValueAsString(clean);
        } catch (Exception e) {
            // Sem o conteúdo no log: são nomes de participantes.
            log.warn("A lista de quem falou veio num formato que não entendi; a reunião segue sem nomes");
            return null;
        }
    }

    /** Os trechos com nome da reunião, ou lista vazia (sem robô, ou o robô não conseguiu ler). */
    public List<SpeakerSegment> timeline(Long meetingId) {
        if (meetingId == null) return List.of();
        for (BotSession s : sessions.findByMeetingId(meetingId)) {
            if (s.getSpeakersJson() == null || s.getSpeakersJson().isBlank()) continue;
            try {
                List<Turn> turns = json.readValue(s.getSpeakersJson(), new TypeReference<List<Turn>>() {});
                List<SpeakerSegment> out = turns.stream()
                        .filter(t -> t.name() != null && !t.name().isBlank() && t.endMs() > t.startMs())
                        .map(t -> new SpeakerSegment(t.startMs(), t.endMs(), NAMED + t.name().strip()))
                        .toList();
                if (!out.isEmpty()) return out;
            } catch (Exception e) {
                log.warn("Reunião {}: não consegui ler quem falou no Meet: {}", meetingId, e.getMessage());
            }
        }
        // Sem robô: a extensão pode ter mandado a mesma linha do tempo (#470).
        String fromExtension = meetings.findById(meetingId).map(app.ouvira.api.model.Meeting::getSpeakersJson).orElse(null);
        if (fromExtension == null || fromExtension.isBlank()) return List.of();
        try {
            List<Turn> turns = json.readValue(fromExtension, new TypeReference<List<Turn>>() {});
            return clean(turns).stream().map(t -> new SpeakerSegment(t.startMs(), t.endMs(), NAMED + t.name())).toList();
        } catch (Exception e) {
            log.warn("Reunião {}: não consegui ler quem falou (extensão): {}", meetingId, e.getMessage());
            return List.of();
        }
    }

    /** O nome de um falante {@code "nome:<Nome>"}, ou null para os falantes da diarização. */
    public static String nameOf(String speakerId) {
        return speakerId != null && speakerId.startsWith(NAMED) ? speakerId.substring(NAMED.length()) : null;
    }
}
