package app.ouvira.api.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Os dois campos são opcionais; o nome, quando enviado, não pode ser vazio. */
public record UpdateMeRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "Informe seu nome.")
        @Size(max = 80, message = "Esse nome é longo demais.") String name,
        Boolean notifyEmail) {}
