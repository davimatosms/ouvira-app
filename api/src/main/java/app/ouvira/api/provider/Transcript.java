package app.ouvira.api.provider;

import java.util.List;

/** Resultado da transcrição: texto completo, idioma e trechos com tempos em ms. */
public record Transcript(String language, String text, List<Segment> segments) {

    /** {@code words} são os pedaços do próprio {@code text}, na ordem e com a pontuação; vazia quando o fornecedor não deu o tempo por palavra. */
    public record Segment(long startMs, long endMs, String text, List<Word> words) {
        public Segment(long startMs, long endMs, String text) {
            this(startMs, endMs, text, List.of());
        }

        /** O mesmo trecho {@code ms} depois. */
        public Segment shift(long ms) {
            return new Segment(startMs + ms, endMs + ms, text,
                    words.stream().map(w -> new Word(w.startMs() + ms, w.endMs() + ms, w.text())).toList());
        }
    }

    public record Word(long startMs, long endMs, String text) {}
}
