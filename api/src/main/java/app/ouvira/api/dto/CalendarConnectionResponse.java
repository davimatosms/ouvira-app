package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/**
 * Uma agenda que dá para conectar. {@code needsReconnect}: o acesso foi revogado ou venceu.
 * {@code needsEditScope}: dá para pôr o robô no convite, mas falta conectar de novo para dar essa permissão (#472).
 */
public record CalendarConnectionResponse(String tipo, String label, boolean available, boolean connected,
                                         String accountEmail, OffsetDateTime lastSyncedAt, boolean needsReconnect,
                                         boolean needsEditScope) {}
