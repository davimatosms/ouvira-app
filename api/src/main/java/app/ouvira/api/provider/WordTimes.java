package app.ouvira.api.provider;

import app.ouvira.api.provider.GroqSpeechToText.GroqSegment;
import app.ouvira.api.provider.GroqSpeechToText.GroqWord;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Liga o tempo de cada palavra ao texto do trecho. A lista de palavras da Groq vem solta, para o áudio inteiro, e pode
 * vir sem pontuação; quem manda no texto é o trecho, e a lista só empresta os tempos.
 */
final class WordTimes {

    /** Quantas palavras da lista podem sobrar sem par antes de a próxima bater com o texto. */
    private static final int LOOK_AHEAD = 6;
    /** Folga entre o tempo da palavra e o do trecho dela. */
    private static final double SLACK_SEC = 1.0;
    /** Com menos que isto das palavras casadas, o trecho fica sem tempo por palavra. */
    private static final double MIN_MATCHED = 0.8;

    private WordTimes() {}

    /** Trechos sem um casamento confiável ficam fora do mapa. */
    static Map<GroqSegment, List<Transcript.Word>> bySegment(List<GroqSegment> segments, List<GroqWord> words) {
        Map<GroqSegment, List<Transcript.Word>> out = new IdentityHashMap<>();
        if (words == null || words.isEmpty()) return out;
        int next = 0;
        for (GroqSegment seg : segments) {
            if (seg.text() == null || seg.text().isBlank()) continue;
            while (next < words.size() && words.get(next).end() < seg.start() - SLACK_SEC) next++;
            String[] tokens = seg.text().strip().split("\\s+");
            long[][] times = new long[tokens.length][];
            int spoken = 0;
            int matched = 0;
            for (int t = 0; t < tokens.length; t++) {
                String token = letters(tokens[t]);
                if (token.isEmpty()) continue;   // pontuação solta
                spoken++;
                for (int i = next; i < Math.min(words.size(), next + LOOK_AHEAD); i++) {
                    if (words.get(i).start() > seg.end() + SLACK_SEC) break;
                    int end = match(token, words, i);
                    if (end < 0) continue;
                    times[t] = new long[] {ms(words.get(i).start()), ms(words.get(end - 1).end())};
                    next = end;
                    matched++;
                    break;
                }
            }
            if (spoken == 0 || matched < MIN_MATCHED * spoken) continue;
            out.put(seg, fill(tokens, times, ms(seg.start()), ms(seg.end())));
        }
        return out;
    }

    /** O fim (exclusivo) das palavras que formam {@code token} a partir de {@code from} ("guarda" + "-chuva"), ou -1. */
    private static int match(String token, List<GroqWord> words, int from) {
        String rest = token;
        for (int i = from; i < words.size(); i++) {
            String w = letters(words.get(i).word());
            if (!rest.startsWith(w) || (i == from && w.isEmpty())) return -1;
            rest = rest.substring(w.length());
            if (rest.isEmpty()) return i + 1;
        }
        return -1;
    }

    /** Palavra sem par ocupa o espaço entre as vizinhas. */
    private static List<Transcript.Word> fill(String[] tokens, long[][] times, long segStart, long segEnd) {
        List<Transcript.Word> out = new ArrayList<>(tokens.length);
        long previous = segStart;
        for (int t = 0; t < tokens.length; t++) {
            long[] time = times[t];
            if (time == null) {
                long until = segEnd;
                for (int k = t + 1; k < tokens.length; k++) {
                    if (times[k] != null) {
                        until = times[k][0];
                        break;
                    }
                }
                time = new long[] {previous, Math.max(previous, until)};
            }
            out.add(new Transcript.Word(time[0], Math.max(time[0], time[1]), tokens[t]));
            previous = Math.max(time[0], time[1]);
        }
        return out;
    }

    private static String letters(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static long ms(double seconds) {
        return Math.round(seconds * 1000);
    }
}
