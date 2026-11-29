package app.ouvira.api.provider;

import java.util.List;

/** Resultado da transcrição: texto completo, idioma e trechos com tempos em ms. */
public record Transcript(String language, String text, List<Segment> segments) {
    public record Segment(long startMs, long endMs, String text) {}
}
