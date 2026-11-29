package app.ouvira.api.provider;

/** Quem falou quando, ex.: speakerId = "SPEAKER_00". */
public record SpeakerSegment(long startMs, long endMs, String speakerId) {}
