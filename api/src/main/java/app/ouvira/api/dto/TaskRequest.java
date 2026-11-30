package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TaskRequest(
        @NotBlank(message = "Escreva a tarefa.") @Size(max = 500, message = "A tarefa pode ter até 500 caracteres.") String text,
        @Size(max = 80, message = "O responsável pode ter até 80 caracteres.") String owner,
        LocalDate due) {}
