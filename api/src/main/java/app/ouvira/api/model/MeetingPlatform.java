package app.ouvira.api.model;

/** Onde a reunião acontece. O robô entra em Meet e Teams; Zoom fica para depois (ver docs/arquitetura-integracoes.md). */
public enum MeetingPlatform {
    MEET("Google Meet", "bot_meet", true),
    TEAMS("Microsoft Teams", "bot_teams", true),
    ZOOM("Zoom", "bot_zoom", false);

    private final String label;
    private final String meetingSource;
    private final boolean supported;

    MeetingPlatform(String label, String meetingSource, boolean supported) {
        this.label = label;
        this.meetingSource = meetingSource;
        this.supported = supported;
    }

    public String label() { return label; }

    /** Valor de {@code meeting.source} das reuniões gravadas pelo robô nesta plataforma. */
    public String meetingSource() { return meetingSource; }

    public boolean supported() { return supported; }
}
