package app.ouvira.api.service;

import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.provider.Transcript;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dá a cada trecho de fala o falante com maior sobreposição de tempo e junta trechos seguidos do mesmo falante. Com o
 * tempo por palavra (#514), o trecho é cortado onde o falante muda.
 */
public final class Aligner {

    public record Turn(String speakerId, long startMs, long endMs, String text) {}

    private static final String FALLBACK = "SPEAKER_00";
    /** Voz sem nome do Meet que falou menos que isto (e menos que {@link #TINY_SHARE} do total) pode ser sobra do agrupamento. */
    static final long TINY_MS = 10_000;
    static final double TINY_SHARE = 0.05;
    /**
     * Com nomes, a sobra só vai para quem está a até isto dela: é a demora do Meet para acender e apagar o nome (a mesma
     * de {@link NameOffset#MIN_SHIFT_MS}). Mais longe, pode ser uma pessoa que a tela não mostrou.
     */
    static final long NEAR_MS = 1_000;
    /** Sem nomes, só some o fragmento menor que isto e colado, dos dois lados, na fala de uma mesma pessoa. */
    static final long TINY_ALONE_MS = 1_000;
    static final long GLUED_MS = 300;
    /** Abaixo disto, a mudança de falante no meio do trecho precisa de prova para não ser ruído. */
    static final int SHORT_WORDS = 3;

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
        speakers = absorbTiny(speakers, named);
        Map<String, String> nameOfLabel = namesByLabel(speakers, named);
        // um grupo que quase não falou ainda pode levar um trecho inteiro, como sempre, mas não corta a fala de outro
        Set<String> tiny = tinyLabels(speakers, nameOfLabel.keySet());
        named.forEach(n -> tiny.remove(n.speakerId()));   // a sobra absorvida já leva o nome de uma pessoa de verdade
        List<SpeakerSegment> voices = speakers.stream().filter(s -> !tiny.contains(s.speakerId())).toList();
        List<Turn> turns = new ArrayList<>();
        String previous = null;
        for (Transcript.Segment seg : transcript.segments()) {
            String speaker = bestSpeaker(seg, named);
            if (speaker == null) {
                String label = bestSpeaker(seg, speakers);
                speaker = label == null ? null : nameOfLabel.getOrDefault(label, label);
            }
            List<Turn> pieces = tiny.contains(speaker) ? List.of() : split(seg, named, voices, nameOfLabel);
            if (pieces.isEmpty()) {
                if (speaker == null) speaker = previous != null ? previous : FALLBACK;
                pieces = List.of(new Turn(speaker, seg.startMs(), seg.endMs(), seg.text().trim()));
            }
            for (Turn piece : pieces) {
                Turn last = turns.isEmpty() ? null : turns.get(turns.size() - 1);
                if (last != null && last.speakerId().equals(piece.speakerId())) {
                    turns.set(turns.size() - 1, new Turn(piece.speakerId(), last.startMs(), piece.endMs(),
                            last.text() + " " + piece.text()));
                } else {
                    turns.add(piece);
                }
                previous = piece.speakerId();
            }
        }
        return turns;
    }

    /** Palavras seguidas ({@code from} até {@code to}, exclusivo) da mesma pessoa. {@code proven}: o nome do Meet sustenta todas. */
    private record Run(String speaker, int from, int to, boolean proven) {
        int size() {
            return to - from;
        }
    }

    /** O trecho cortado onde o falante muda. Vazio quando não há tempo por palavra ou ninguém coincide com elas. */
    private static List<Turn> split(Transcript.Segment seg, List<SpeakerSegment> named, List<SpeakerSegment> speakers,
                                    Map<String, String> nameOfLabel) {
        List<Transcript.Word> words = inside(seg);
        List<Run> runs = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            Run last = runs.isEmpty() ? null : runs.get(runs.size() - 1);
            Run word = speakerOf(words.get(i), i, last == null ? null : last.speaker(), named, speakers, nameOfLabel);
            // sem ninguém na hora da palavra, ela fica com quem vinha falando (ou, no começo, com quem fala em seguida)
            if (word.speaker() == null) word = new Run(last == null ? null : last.speaker(), i, i + 1, last != null && last.proven());
            if (last != null && last.speaker() == null) word = new Run(word.speaker(), last.from(), i + 1, word.proven());
            else if (last != null && last.speaker().equals(word.speaker())) {
                word = new Run(last.speaker(), last.from(), i + 1, last.proven() && word.proven());
            } else {
                runs.add(word);
                continue;
            }
            runs.set(runs.size() - 1, word);
        }
        if (runs.isEmpty() || runs.get(0).speaker() == null) return List.of();
        smooth(runs, words);
        List<Turn> out = new ArrayList<>();
        for (Run run : runs) {
            long start = run.from() == 0 ? seg.startMs() : words.get(run.from()).startMs();
            long end = run.to() == words.size() ? seg.endMs() : words.get(run.to() - 1).endMs();
            String text = words.subList(run.from(), run.to()).stream().map(Transcript.Word::text).collect(Collectors.joining(" "));
            out.add(new Turn(run.speaker(), start, Math.max(start, end), text));
        }
        return out;
    }

    /** As palavras presas ao tempo do trecho e com inícios crescentes: a tela ordena os turnos pelo início. */
    private static List<Transcript.Word> inside(Transcript.Segment seg) {
        List<Transcript.Word> out = new ArrayList<>();
        long next = seg.startMs();
        for (Transcript.Word w : seg.words()) {
            long latest = seg.endMs() - (seg.words().size() - out.size());   // deixa 1 ms para cada palavra que falta
            long start = Math.max(next, Math.min(w.startMs(), latest));
            out.add(new Transcript.Word(start, Math.max(start, Math.min(w.endMs(), seg.endMs())), w.text()));
            next = start + 1;
        }
        return out;
    }

    /** Quem falou a palavra: o nome do Meet; com dois nomes ao mesmo tempo, a voz desempata; sem nome, a voz decide. */
    private static Run speakerOf(Transcript.Word word, int i, String previous, List<SpeakerSegment> named,
                                 List<SpeakerSegment> speakers, Map<String, String> nameOfLabel) {
        long end = Math.max(word.endMs(), word.startMs() + 1);
        String label = best(overlaps(word.startMs(), end, speakers));
        String voice = label == null ? null : nameOfLabel.getOrDefault(label, label);
        Map<String, Long> names = overlaps(word.startMs(), end, named);
        if (names.isEmpty()) return new Run(voice, i, i + 1, false);
        List<String> strong = names.entrySet().stream().filter(e -> 2 * e.getValue() >= end - word.startMs())
                .map(Map.Entry::getKey).toList();
        if (strong.size() == 1) return new Run(strong.get(0), i, i + 1, true);
        if (voice != null && names.containsKey(voice)) return new Run(voice, i, i + 1, strong.contains(voice));
        return new Run(previous != null && names.containsKey(previous) ? previous : best(names), i, i + 1, false);
    }

    /**
     * Junta ao vizinho a troca de uma ou duas palavras que parece ruído. Ela só fica quando os nomes do Meet a sustentam
     * e, na ponta do trecho, quando também cai num fim de frase: ali costuma ser só o nome acendendo ou apagando atrasado.
     */
    private static void smooth(List<Run> runs, List<Transcript.Word> words) {
        while (runs.size() > 1) {
            int weak = -1;
            for (int i = 0; i < runs.size(); i++) {
                Run run = runs.get(i);
                if (run.size() >= SHORT_WORDS || (weak >= 0 && runs.get(weak).size() <= run.size())) continue;
                boolean edge = i == 0 || i == runs.size() - 1;
                int cut = i == 0 ? run.to() : run.from();   // onde o trecho seria cortado
                if (!run.proven() || (edge && !words.get(cut - 1).text().matches(".*[.?!…]\\W*"))) weak = i;
            }
            if (weak < 0) return;
            int into = weak == 0 ? 1 : weak == runs.size() - 1 || runs.get(weak - 1).size() >= runs.get(weak + 1).size()
                    ? weak - 1 : weak + 1;
            merge(runs, Math.min(weak, into), runs.get(into));
            for (int i = runs.size() - 1; i > 0; i--) {
                if (runs.get(i).speaker().equals(runs.get(i - 1).speaker())) merge(runs, i - 1, runs.get(i - 1));
            }
        }
    }

    private static void merge(List<Run> runs, int first, Run winner) {
        Run next = runs.remove(first + 1);
        runs.set(first, new Run(winner.speaker(), runs.get(first).from(), next.to(), winner.proven()));
    }

    /**
     * Os grupos minúsculos da diarização viram o vizinho mais próximo no tempo (#514). Com nomes do Meet, quem fala
     * aparece na tela; um grupo pequeno que nunca coincidiu com um nome e está colado em alguém é sobra. Sem nomes,
     * falar pouco é normal, e só some o fragmento preso no meio da fala contínua de uma pessoa.
     */
    static List<SpeakerSegment> absorbTiny(List<SpeakerSegment> speakers, List<SpeakerSegment> named) {
        Set<String> tiny = named.isEmpty() ? new HashSet<>() : tinyLabels(speakers, namesByLabel(speakers, named).keySet());
        if (named.isEmpty()) {
            spokenByLabel(speakers).forEach((label, ms) -> {
                if (ms < TINY_ALONE_MS) tiny.add(label);
            });
        }
        if (tiny.isEmpty()) return speakers;
        List<SpeakerSegment> anchors = new ArrayList<>(named);
        speakers.stream().filter(s -> !tiny.contains(s.speakerId())).forEach(anchors::add);
        if (!named.isEmpty()) {
            // o grupo com alguma fala longe de todos fica inteiro como falante próprio
            Set<String> far = speakers.stream().filter(s -> anchors.stream().noneMatch(a -> gap(a, s) <= NEAR_MS))
                    .map(SpeakerSegment::speakerId).collect(Collectors.toSet());
            tiny.removeAll(far);
        }
        List<SpeakerSegment> out = new ArrayList<>();
        for (SpeakerSegment s : speakers) {
            String speaker = s.speakerId();
            if (tiny.contains(speaker)) {
                SpeakerSegment before = nearest(anchors, s, true);
                SpeakerSegment after = nearest(anchors, s, false);
                if (named.isEmpty()) {
                    boolean glued = before != null && after != null && before.speakerId().equals(after.speakerId())
                            && gap(before, s) <= GLUED_MS && gap(after, s) <= GLUED_MS;
                    if (glued) speaker = before.speakerId();
                } else if (before != null || after != null) {
                    speaker = (after == null || (before != null && gap(before, s) <= gap(after, s)) ? before : after).speakerId();
                }
            }
            out.add(new SpeakerSegment(s.startMs(), s.endMs(), speaker));
        }
        return out;
    }

    private static Set<String> tinyLabels(List<SpeakerSegment> speakers, Set<String> withName) {
        Map<String, Long> spoken = spokenByLabel(speakers);
        long total = spoken.values().stream().mapToLong(Long::longValue).sum();
        Set<String> out = new HashSet<>();
        spoken.forEach((label, ms) -> {
            if (ms < TINY_MS && ms < TINY_SHARE * total && !withName.contains(label)) out.add(label);
        });
        return out;
    }

    private static Map<String, Long> spokenByLabel(List<SpeakerSegment> speakers) {
        Map<String, Long> spoken = new LinkedHashMap<>();
        for (SpeakerSegment s : speakers) spoken.merge(s.speakerId(), s.endMs() - s.startMs(), Long::sum);
        return spoken;
    }

    private static SpeakerSegment nearest(List<SpeakerSegment> anchors, SpeakerSegment s, boolean before) {
        return anchors.stream().filter(a -> before == a.startMs() < s.startMs())
                .min(Comparator.comparingLong(a -> gap(a, s))).orElse(null);
    }

    private static long gap(SpeakerSegment a, SpeakerSegment b) {
        return Math.max(0, Math.max(a.startMs(), b.startMs()) - Math.min(a.endMs(), b.endMs()));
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
        return best(overlaps(seg.startMs(), seg.endMs(), speakers));
    }

    private static Map<String, Long> overlaps(long startMs, long endMs, List<SpeakerSegment> speakers) {
        Map<String, Long> overlap = new LinkedHashMap<>();
        for (SpeakerSegment s : speakers) {
            long o = Math.min(endMs, s.endMs()) - Math.max(startMs, s.startMs());
            if (o > 0) overlap.merge(s.speakerId(), o, Long::sum);
        }
        return overlap;
    }

    private static String best(Map<String, Long> overlap) {
        return overlap.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
