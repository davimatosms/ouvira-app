package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Médias do coach nas últimas reuniões (até 10) de quem é dono. {@code basis} diz o que a média representa:
 * {@code "voce"} (só o falante identificado como o próprio usuário) ou {@code "geral"} (todos os falantes);
 * {@code note} explica em PT-BR, sobretudo quando não deu para identificar o usuário.
 */
public record CoachTrendsResponse(String basis, String note, int meetingsConsidered, int meetingsIdentified,
                                  Averages averages, List<CoachReportResponse.FillerCount> topFillers,
                                  List<Item> meetings) {

    public record Averages(double wordsPerMinute, double fillersPerMinute, double longestMonologueSec,
                           double interruptionsMade, double interruptionsReceived) {}

    /** Uma reunião da série (da mais recente para a mais antiga); {@code identified} = falante do usuário achado. */
    public record Item(Long meetingId, String title, OffsetDateTime createdAt, boolean identified,
                       String speakerName, double wordsPerMinute, double fillersPerMinute,
                       double longestMonologueSec, int interruptionsMade, int interruptionsReceived) {}
}
