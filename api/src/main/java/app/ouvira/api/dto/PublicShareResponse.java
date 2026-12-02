package app.ouvira.api.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * O que a página pública do link mostra. Sem ids internos e sem nenhum dado da conta do dono.
 * {@code segments} é nulo quando o dono não incluiu a transcrição.
 */
public record PublicShareResponse(String title, String type, OffsetDateTime createdAt, Integer durationSec,
                                  List<SpeakerResponse> speakers, String summary, List<String> decisions,
                                  List<PublicTask> tasks, boolean includeTranscript,
                                  List<SegmentResponse> segments, OffsetDateTime expiresAt) {

    public record PublicTask(String text, String owner, LocalDate due, boolean done, Integer startSec) {}
}
