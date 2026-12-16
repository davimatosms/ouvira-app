package app.ouvira.api.service;

import java.util.Locale;

/** Trecho curto em volta de uma busca, cortado em espaço (#244). */
final class Snippets {

    static final int SIZE = 160;

    private Snippets() {}

    static boolean contains(String text, String query) {
        return text != null && !query.isEmpty() && lower(text).contains(lower(query));
    }

    /** Cerca de {@link #SIZE} caracteres em volta da primeira ocorrência de {@code query}, ou {@code null} sem ocorrência. */
    static String around(String text, String query) {
        if (text == null || query.isEmpty()) return null;
        String flat = text.replaceAll("\\s+", " ").trim();
        int at = lower(flat).indexOf(lower(query));
        if (at < 0) return null;
        if (flat.length() <= SIZE) return flat;
        int start = Math.max(0, at - (SIZE - query.length()) / 2);
        int end = Math.min(flat.length(), start + SIZE);
        start = Math.max(0, end - SIZE);
        if (start > 0) {
            int sp = flat.indexOf(' ', start);
            if (sp >= 0 && sp < at) start = sp + 1;
        }
        if (end < flat.length()) {
            int sp = flat.lastIndexOf(' ', end);
            if (sp > at + query.length()) end = sp;
        }
        return (start > 0 ? "…" : "") + flat.substring(start, end).trim() + (end < flat.length() ? "…" : "");
    }

    private static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
