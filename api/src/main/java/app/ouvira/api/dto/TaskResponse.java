package app.ouvira.api.dto;

import java.time.LocalDate;

/** {@code id} e {@code meetingId} são os ids públicos (UUID, #161). */
public record TaskResponse(java.util.UUID id, java.util.UUID meetingId, String meetingTitle, String text, String owner,
                           LocalDate due, boolean done, Integer startSec) {}
