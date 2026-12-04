package app.ouvira.api.dto;

import java.time.Instant;

/** Estado do aceite. Desligado por padrão: {@code accepted=false}, {@code acceptedAt} e {@code version} nulos. */
public record TrainingConsentResponse(boolean accepted, Instant acceptedAt, String version, String currentVersion) {}
