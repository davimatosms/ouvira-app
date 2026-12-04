package app.ouvira.api.model;

import java.util.Locale;
import java.util.Optional;

/** Serviços para onde dá para exportar tarefas e resumo. O {@code path} é o {tipo} das rotas. */
public enum IntegrationType {
    NOTION("notion", "Notion"),
    TRELLO("trello", "Trello"),
    SLACK("slack", "Slack");

    private final String path;
    private final String label;

    IntegrationType(String path, String label) {
        this.path = path;
        this.label = label;
    }

    public String path() { return path; }
    public String label() { return label; }

    public static Optional<IntegrationType> fromPath(String value) {
        if (value == null) return Optional.empty();
        String v = value.trim().toLowerCase(Locale.ROOT);
        for (IntegrationType t : values()) if (t.path.equals(v)) return Optional.of(t);
        return Optional.empty();
    }
}
