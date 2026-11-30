package app.ouvira.api.dto;

import java.time.LocalDate;

public record TaskResponse(Long id, Long meetingId, String meetingTitle, String text, String owner,
                           LocalDate due, boolean done, Integer startSec) {}
