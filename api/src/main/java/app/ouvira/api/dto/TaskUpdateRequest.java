package app.ouvira.api.dto;

import jakarta.validation.constraints.NotNull;

public record TaskUpdateRequest(@NotNull(message = "Informe se a tarefa está concluída.") Boolean done) {}
