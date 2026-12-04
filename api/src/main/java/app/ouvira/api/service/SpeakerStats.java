package app.ouvira.api.service;

import app.ouvira.api.dto.SpeakerStatResponse;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tempo de fala por falante, calculado dos trechos já alinhados com a diarização. Os falantes saem na ordem
 * em que aparecem em {@code speakers}; quem não falou fica com zero. Porcentagem sobre o tempo total de fala
 * (uma casa decimal) e "turnos" = quantas vezes a palavra passou para aquele falante.
 */
public final class SpeakerStats {

    private SpeakerStats() {}

    /** @param segments trechos em ordem de início */
    public static List<SpeakerStatResponse> compute(List<Speaker> speakers, List<Segment> segments) {
        Map<Long, long[]> acc = new LinkedHashMap<>(); // [ms, turnos]
        for (Speaker s : speakers) acc.put(s.getId(), new long[2]);

        Long previous = null;
        long totalMs = 0;
        for (Segment seg : segments) {
            long[] a = acc.get(seg.getSpeakerId());
            if (a == null) continue;
            long ms = Math.max(0, seg.getEndMs() - seg.getStartMs());
            a[0] += ms;
            totalMs += ms;
            if (!seg.getSpeakerId().equals(previous)) a[1]++;
            previous = seg.getSpeakerId();
        }

        List<SpeakerStatResponse> out = new ArrayList<>();
        for (Speaker s : speakers) {
            long[] a = acc.get(s.getId());
            double percent = totalMs == 0 ? 0 : Math.round(a[0] * 1000.0 / totalMs) / 10.0;
            out.add(new SpeakerStatResponse(s.getLabel(), (int) Math.round(a[0] / 1000.0), percent, (int) a[1]));
        }
        return out;
    }
}
