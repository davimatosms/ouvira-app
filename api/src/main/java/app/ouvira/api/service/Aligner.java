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
        List<Turn> turns = new ArrayList<>();
        String previous = null;
        for (Transcript.Segment seg : transcript.segments()) {
            String speaker = bestSpeaker(seg, speakers);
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

    private static String bestSpeaker(Transcript.Segment seg, List<SpeakerSegment> speakers) {
        Map<String, Long> overlap = new LinkedHashMap<>();
        for (SpeakerSegment s : speakers) {
            long o = Math.min(seg.endMs(), s.endMs()) - Math.max(seg.startMs(), s.startMs());
            if (o > 0) overlap.merge(s.speakerId(), o, Long::sum);
        }
        return overlap.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
