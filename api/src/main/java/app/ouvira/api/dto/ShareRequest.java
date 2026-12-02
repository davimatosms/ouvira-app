package app.ouvira.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** {@code includeTranscript} nulo = false; {@code expiresInDays} nulo = sem validade. */
public record ShareRequest(Boolean includeTranscript,
                           @Min(value = 1, message = "A validade vai de 1 a 30 dias.")
                           @Max(value = 30, message = "A validade vai de 1 a 30 dias.")
                           Integer expiresInDays) {}
