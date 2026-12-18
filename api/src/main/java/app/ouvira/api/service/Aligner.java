package app.ouvira.api.service;

import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.provider.Transcript;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Dá a cada trecho de fala o falante com maior sobreposição de tempo e junta trechos seguidos do mesmo falante. */
public final class Aligner {

    public record Turn(String speakerId, long startMs, long endMs, String text) {}

    private static final String FALLBACK = "SPEAKER_00";

    private Aligner() {}

    public static List<Turn> align(Transcript transcript, List<SpeakerSegment> speakers) {
        return align(transcript, List.of(), speakers);
    }

    /**
     * Com os nomes do Meet (#443): cada trecho fica com o nome que mais coincide no tempo. Sem coincidência (o Meet
     * não mostrou ninguém falando ali), vale a diarização, e o falante dela recebe o nome que mais coincidiu com ele
     * na reunião inteira; sem nenhum, fica "SPEAKER_NN" e vira "Falante N" na tela.
     */
    public static List<Turn> align(Transcript transcript, List<SpeakerSegment> named, List<SpeakerSegment> speakers) {
        Map<String, String> nameOfLabel = namesByLabel(speakers, named);
        List<Turn> turns = new ArrayList<>();
        String previous = null;
        for (Transcript.Segment seg : transcript.segments()) {
            String speaker = bestSpeaker(seg, named);
            if (speaker == null) {
                String label = bestSpeaker(seg, speakers);
                speaker = label == null ? null : nameOfLabel.getOrDefault(label, label);
            }
            if (speaker == null) speaker = previous != null ? previous : FALLBACK;
            Turn last = turns.isEmpty() ? null : turns.get(turns.size() - 1);
            if (last != null && last.speakerId().equals(speaker)) {
                turns.set(turns.size() - 1, new Turn(speaker, last.startMs(), seg.endMs(),
                        last.text() + " " + seg.text().trim()));
            } else {
                turns.add(new Turn(speaker, seg.startMs(), seg.endMs(), seg.text().trim()));
            }
            previous = speaker;
        }
        return turns;
    }

    /** Para cada falante da diarização, o nome do Meet que mais coincidiu com ele no tempo. */
    static Map<String, String> namesByLabel(List<SpeakerSegment> speakers, List<SpeakerSegment> named) {
        Map<String, Map<String, Long>> overlap = new LinkedHashMap<>();
        for (SpeakerSegment d : speakers) {
            for (SpeakerSegment n : named) {
                long o = Math.min(d.endMs(), n.endMs()) - Math.max(d.startMs(), n.startMs());
                if (o > 0) overlap.computeIfAbsent(d.speakerId(), k -> new LinkedHashMap<>()).merge(n.speakerId(), o, Long::sum);
            }
        }
        Map<String, String> out = new LinkedHashMap<>();
        overlap.forEach((label, byName) -> byName.entrySet().stream().max(Map.Entry.comparingByValue())
                .ifPresent(best -> out.put(label, best.getKey())));
        return out;
    }

    private static String bestSpeaker(Transcript.Segment seg, List<SpeakerSegment> speakers) {
        Map<String, Long> overlap = new LinkedHashMap<>();
        for (SpeakerSegment s : speakers) {
            long o = Math.min(seg.endMs(), s.endMs()) - Math.max(seg.startMs(), s.startMs());
            if (o > 0) overlap.merge(s.speakerId(), o, Long::sum);
        }
        return overlap.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
