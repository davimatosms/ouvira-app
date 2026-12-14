package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/** Um envio de reunião que deu certo: serviço ({@code notion}, {@code trello}, {@code slack}), conteúdo e quando. */
public record MeetingExportResponse(String tipo, String conteudo, int createdCount, String url, OffsetDateTime createdAt) {}
