package app.ouvira.api.service;

import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.provider.Embedder;
import app.ouvira.api.repository.ChunkRepository;
import app.ouvira.api.repository.ChunkRepository.NewChunk;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Indexa a transcrição de uma reunião para o Perguntar: agrupa os trechos, gera embeddings e grava em {@code chunk}. */
@Service
public class ChunkIndexer {

    /** O modelo de embeddings enxerga ~256 tokens (~800 caracteres em PT-BR); ficamos abaixo. */
    static final int MAX_CHARS = 600;

    private final SegmentRepository segments;
    private final MeetingRepository meetings;
    private final ChunkRepository chunks;
    private final Embedder embedder;

    public ChunkIndexer(SegmentRepository segments, MeetingRepository meetings, ChunkRepository chunks, Embedder embedder) {
        this.segments = segments;
        this.meetings = meetings;
        this.chunks = chunks;
        this.embedder = embedder;
    }

    /** Reindexar substitui os trechos anteriores da reunião. */
    public void index(long meetingId) {
        Meeting meeting = meetings.findById(meetingId).orElseThrow();
        List<NewChunk> rows = new ArrayList<>();
        for (Draft d : group(segments.findByMeetingIdOrderByStartMsAsc(meetingId))) {
            rows.add(new NewChunk(d.startMs, d.endMs, List.copyOf(d.speakerIds), d.text.toString(),
                    embedder.embed(d.text.toString())));
        }
        chunks.replaceMeeting(meeting.getOwnerId(), meetingId, embedder.modelName(), rows);
    }

    static final class Draft {
        final int startMs;
        int endMs;
        final StringBuilder text = new StringBuilder();
        final Set<Long> speakerIds = new LinkedHashSet<>();

        Draft(int startMs) {
            this.startMs = startMs;
        }
    }

    /** Junta trechos consecutivos até {@link #MAX_CHARS}; um trecho maior que isso é partido nas palavras. */
    static List<Draft> group(List<Segment> segs) {
        List<Draft> out = new ArrayList<>();
        Draft cur = null;
        for (Segment s : segs) {
            String text = s.getText() == null ? "" : s.getText().strip();
            if (text.isEmpty()) continue;
            for (String part : split(text)) {
                if (cur != null && cur.text.length() + 1 + part.length() > MAX_CHARS) {
                    out.add(cur);
                    cur = null;
                }
                if (cur == null) cur = new Draft(s.getStartMs());
                if (cur.text.length() > 0) cur.text.append(' ');
                cur.text.append(part);
                cur.endMs = s.getEndMs();
                if (s.getSpeakerId() != null) cur.speakerIds.add(s.getSpeakerId());
            }
        }
        if (cur != null) out.add(cur);
        return out;
    }

    private static List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        String rest = text;
        while (rest.length() > MAX_CHARS) {
            int cut = rest.lastIndexOf(' ', MAX_CHARS);
            if (cut <= 0) cut = MAX_CHARS;
            parts.add(rest.substring(0, cut).strip());
            rest = rest.substring(cut).strip();
        }
        if (!rest.isEmpty()) parts.add(rest);
        return parts;
    }
}
