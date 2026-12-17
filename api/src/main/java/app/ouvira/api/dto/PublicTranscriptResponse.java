package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * O que a página pública da transcrição mostra (#317): título, data, falantes e o texto. Sem resumo,
 * decisões, tarefas, áudio, ids internos ou dados da conta do dono.
 */
public record PublicTranscriptResponse(String title, OffsetDateTime createdAt, Integer durationSec,
                                       List<SpeakerResponse> speakers, List<SegmentResponse> segments) {}
