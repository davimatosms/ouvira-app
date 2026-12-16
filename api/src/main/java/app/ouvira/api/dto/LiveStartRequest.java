package app.ouvira.api.dto;

import jakarta.validation.constraints.Size;

/** {@code type}: os mesmos tipos do upload ({@code geral}, {@code daily}, {@code 1:1}...); sem ele, {@code geral}. */
public record LiveStartRequest(@Size(max = 200, message = "O título pode ter até 200 caracteres.") String title,
                               @Size(max = 30, message = "Tipo de reunião inválido.") String type) {}
