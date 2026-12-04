package app.ouvira.api.dto;

/** Assunto da reunião, com início e fim em segundos. */
public record TopicResponse(String title, int startSec, int endSec) {}
