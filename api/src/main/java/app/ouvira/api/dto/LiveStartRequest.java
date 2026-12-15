package app.ouvira.api.dto;

import jakarta.validation.constraints.Size;

public record LiveStartRequest(@Size(max = 200, message = "O título pode ter até 200 caracteres.") String title) {}
