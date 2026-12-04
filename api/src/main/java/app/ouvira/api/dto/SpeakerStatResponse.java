package app.ouvira.api.dto;

/** Tempo de fala de um falante: {@code label} é o mesmo de {@code speakers[].label}. */
public record SpeakerStatResponse(String label, int seconds, double percent, int turns) {}
