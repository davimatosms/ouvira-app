package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TeamRequest(@NotBlank(message = "Dê um nome à equipe.")
                          @Size(max = 80, message = "O nome da equipe pode ter até 80 caracteres.") String name) {}
