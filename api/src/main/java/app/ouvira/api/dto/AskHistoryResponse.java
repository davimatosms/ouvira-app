package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/** Uma pergunta do histórico do Perguntar, com a resposta e as citações que ela recebeu. */
public record AskHistoryResponse(String id, String question, String answer, List<AskResponse.Citation> citations,
                                 OffsetDateTime createdAt) {}
