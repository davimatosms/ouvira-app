package app.ouvira.api.dto;

import java.util.List;

/** Resposta de {@code POST /api/ask}. {@code meetingId} vai como texto, como o front espera. */
public record AskResponse(String answer, List<Citation> citations) {

    public record Citation(String meetingId, String meetingTitle, int startSec, String quote) {}
}
