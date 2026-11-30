package app.ouvira.api.dto;

/** {@code speaker} é o label do falante (ex.: SPEAKER_00). */
public record SegmentResponse(String speaker, int startSec, int endSec, String text) {}
