package app.ouvira.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code version} é a versão do texto que a pessoa viu; obrigatória ao aceitar. */
public record TrainingConsentRequest(
        @NotNull(message = "Informe se aceita ou não.") Boolean accepted,
        @Size(max = 40, message = "A versão do texto pode ter até 40 caracteres.") String version) {}
