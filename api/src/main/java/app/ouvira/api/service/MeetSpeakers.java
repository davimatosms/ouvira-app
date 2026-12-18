package app.ouvira.api.service;

import app.ouvira.api.model.BotSession;
import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.repository.BotSessionRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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

    private final BotSessionRepository sessions;
    private final ObjectMapper json;

    public MeetSpeakers(BotSessionRepository sessions, ObjectMapper json) {
        this.sessions = sessions;
        this.json = json;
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
        return List.of();
    }

    /** O nome de um falante {@code "nome:<Nome>"}, ou null para os falantes da diarização. */
    public static String nameOf(String speakerId) {
        return speakerId != null && speakerId.startsWith(NAMED) ? speakerId.substring(NAMED.length()) : null;
    }
}
