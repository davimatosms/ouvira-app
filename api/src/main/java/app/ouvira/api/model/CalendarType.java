package app.ouvira.api.model;

import java.util.Locale;
import java.util.Optional;

/** Agendas que dá para conectar. O {@code path} é o {tipo} das rotas; DEMO é a agenda de mentira para dev e demonstração. */
public enum CalendarType {
    GOOGLE("google", "Google Calendar"),
    OUTLOOK("outlook", "Outlook"),
    DEMO("demo", "Agenda de demonstração");

    private final String path;
    private final String label;

    CalendarType(String path, String label) {
        this.path = path;
        this.label = label;
    }

    public String path() { return path; }
    public String label() { return label; }

    public static Optional<CalendarType> fromPath(String value) {
        if (value == null) return Optional.empty();
        String v = value.trim().toLowerCase(Locale.ROOT);
        for (CalendarType t : values()) if (t.path.equals(v)) return Optional.of(t);
        return Optional.empty();
    }
}
