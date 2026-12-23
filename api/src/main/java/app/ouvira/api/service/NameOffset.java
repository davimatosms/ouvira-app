package app.ouvira.api.service;

import app.ouvira.api.provider.SpeakerSegment;
import java.util.BitSet;
import java.util.List;

/**
 * Acha o atraso constante entre os nomes do Meet e o áudio (#514): o robô antigo contava os nomes 6 a 7 s depois do
 * início da gravação. Compara "algum nome falando" com "alguma voz no áudio" em cada deslocamento possível e só corrige
 * quando um deles casa muito melhor que zero.
 */
final class NameOffset {

    static final int STEP_MS = 100;
    static final int MIN_MS = -3_000;
    static final int MAX_MS = 10_000;
    /** Nas três reuniões medidas na #514 o ganho foi de 0,21 a 0,45, e o melhor ponto ficou entre 0,39 e 0,76. */
    static final double MIN_GAIN = 0.15;
    static final double MIN_BEST = 0.35;
    /** Menos que isto é a própria demora do Meet para acender e apagar o nome. */
    static final int MIN_SHIFT_MS = 1_000;
    /** Em áudio curto, um casamento bom pode ser coincidência. */
    static final int MIN_AUDIO_MS = 180_000;
    private static final int MAX_AUDIO_MS = 3 * 60 * 60 * 1000;

    /** {@code shiftMs} é o que somar aos nomes (0 = não mexer). */
    record Result(int shiftMs, int bestMs, double atZero, double best) {}

    private NameOffset() {}

    /** Null quando não há o que comparar (sem nomes, sem diarização ou áudio curto). */
    static Result find(List<SpeakerSegment> named, List<SpeakerSegment> voices) {
        if (named.isEmpty() || voices.isEmpty()) return null;
        long end = Math.min(MAX_AUDIO_MS, voices.stream().mapToLong(SpeakerSegment::endMs).max().orElse(0));
        if (end < MIN_AUDIO_MS) return null;
        int length = (int) (end / STEP_MS);
        BitSet names = presence(named, length);
        BitSet voice = presence(voices, length);
        double atZero = correlation(names, voice, 0, length);
        double best = atZero;
        int bestMs = 0;
        for (int ms = MIN_MS; ms <= MAX_MS; ms += STEP_MS) {
            double c = correlation(names, voice, ms / STEP_MS, length);
            if (c > best) {
                best = c;
                bestMs = ms;
            }
        }
        boolean clear = best >= MIN_BEST && best - atZero >= MIN_GAIN && Math.abs(bestMs) >= MIN_SHIFT_MS
                && bestMs > MIN_MS && bestMs < MAX_MS;   // na borda, o pico de verdade pode estar fora da faixa
        return new Result(clear ? bestMs : 0, bestMs, atZero, best);
    }

    static List<SpeakerSegment> shift(List<SpeakerSegment> named, long ms) {
        if (ms == 0) return named;
        return named.stream().filter(n -> n.endMs() + ms > 0)
                .map(n -> new SpeakerSegment(Math.max(0, n.startMs() + ms), n.endMs() + ms, n.speakerId())).toList();
    }

    private static BitSet presence(List<SpeakerSegment> segments, int length) {
        BitSet out = new BitSet(length);
        for (SpeakerSegment s : segments) {
            int from = (int) Math.min(length, Math.max(0, s.startMs() / STEP_MS));
            int to = (int) Math.min(length, Math.max(0, s.endMs() / STEP_MS));
            if (to > from) out.set(from, to);
        }
        return out;
    }

    /** Correlação entre os nomes andados {@code shift} passos e a voz, só onde os dois existem. */
    private static double correlation(BitSet names, BitSet voice, int shift, int length) {
        BitSet n = shift >= 0 ? names.get(0, length - shift) : names.get(-shift, length);
        BitSet v = shift >= 0 ? voice.get(shift, length) : voice.get(0, length + shift);
        double total = length - Math.abs(shift);
        double pn = n.cardinality() / total;
        double pv = v.cardinality() / total;
        n.and(v);
        double spread = Math.sqrt(pn * (1 - pn) * pv * (1 - pv));
        return spread == 0 ? 0 : (n.cardinality() / total - pn * pv) / spread;
    }
}
