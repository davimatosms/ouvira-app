package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/** Um serviço no {@code GET /api/integrations}: {@code available} = configurado no servidor; {@code connected} = o usuário conectou. */
public record IntegrationResponse(String tipo, String name, boolean available, boolean connected,
                                  String account, OffsetDateTime connectedAt) {}
