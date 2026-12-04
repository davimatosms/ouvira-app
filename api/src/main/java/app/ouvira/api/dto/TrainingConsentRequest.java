package app.ouvira.api.dto;

import jakarta.validation.constraints.NotNull;

/** {@code version} é a versão do texto que a pessoa viu; obrigatória ao aceitar. */
public record TrainingConsentRequest(@NotNull(message = "Informe se aceita ou não.") Boolean accepted, String version) {}
