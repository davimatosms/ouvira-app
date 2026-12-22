package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/**
 * Uma agenda que dá para conectar. {@code needsReconnect}: o acesso foi revogado ou venceu.
 * {@code needsEditScope}: dá para pôr o robô no convite, mas falta conectar de novo para dar essa permissão (#472).
 * {@code syncedUntil}: até que data a agenda foi lida; nulo se ainda não houve leitura completa.
 */
public record CalendarConnectionResponse(String tipo, String label, boolean available, boolean connected,
                                         String accountEmail, OffsetDateTime lastSyncedAt, boolean needsReconnect,
                                         boolean needsEditScope, OffsetDateTime syncedUntil) {}
