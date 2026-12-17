package app.ouvira.bot;

import app.ouvira.bot.platform.SpeakerTurn;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Quem falou e quando, contado a partir do início da gravação, para a transcrição trazer o nome de cada pessoa em vez
 * de "Falante 1" (#443). Recebe os trechos lidos na tela do Meet, tira o próprio robô, junta pedaços seguidos da mesma
 * pessoa e manda para a API no formato {@code {name, startMs, endMs}}.
 */
final class SpeakerTimeline {

    /** Teto de trechos guardados (a API aceita até 20 mil); uma reunião de horas fica bem abaixo disto. */
    static final int MAX_TURNS = 10_000;
    /** Pausas menores que isto, da mesma pessoa, viram um trecho só. */
    static final long JOIN_GAP_MS = 1_500;
    static final int MAX_NAME = 200;

    record Turn(String name, long startMs, long endMs) {}

    private final Instant recordingStart;
    private final String botName;
    private final List<Turn> turns = new ArrayList<>();

    SpeakerTimeline(Instant recordingStart, String botName) {
        this.recordingStart = recordingStart;
        this.botName = botName == null ? "" : botName.strip();
    }

    void add(List<SpeakerTurn> raw) {
        long base = recordingStart.toEpochMilli();
        for (SpeakerTurn t : raw) {
            if (turns.size() >= MAX_TURNS) return;
            String name = clean(t.name());
            if (name == null) continue;
            long start = Math.max(0, t.startEpochMs() - base);
            long end = t.endEpochMs() - base;
            if (end <= start) continue;
            turns.add(new Turn(name, start, end));
        }
    }

    /** Os trechos em ordem, com os pedaços seguidos da mesma pessoa juntos. */
    List<Turn> turns() {
        List<Turn> sorted = new ArrayList<>(turns);
        sorted.sort(Comparator.comparingLong(Turn::startMs));
        List<Turn> out = new ArrayList<>();
        for (Turn t : sorted) {
            Turn prev = out.isEmpty() ? null : out.get(out.size() - 1);
            if (prev != null && prev.name().equals(t.name()) && t.startMs() - prev.endMs() <= JOIN_GAP_MS) {
                out.set(out.size() - 1, new Turn(prev.name(), prev.startMs(), Math.max(prev.endMs(), t.endMs())));
            } else {
                out.add(t);
            }
        }
        return out;
    }

    /** Quantas pessoas diferentes apareceram falando. */
    long people() {
        return turns.stream().map(t -> t.name().toLowerCase(Locale.ROOT)).distinct().count();
    }

    private String clean(String raw) {
        if (raw == null) return null;
        String name = raw.replaceAll("\\s+", " ").strip();
        name = name.replaceAll("(?i)\\s*\\((you|você|voce)\\)$", "").strip();
        if (name.isEmpty() || name.length() > MAX_NAME) return null;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.equals("you") || lower.equals("você") || lower.equals("voce")) return null;
        if (!botName.isEmpty() && lower.equals(botName.toLowerCase(Locale.ROOT))) return null;
        return name;
    }
}
