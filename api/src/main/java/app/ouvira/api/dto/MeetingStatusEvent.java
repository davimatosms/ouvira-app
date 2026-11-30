package app.ouvira.api.dto;

public record MeetingStatusEvent(String status, String step, int progress) {}
