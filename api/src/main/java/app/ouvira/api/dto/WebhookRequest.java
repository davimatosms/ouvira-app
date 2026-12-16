package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Cria um webhook. Eventos: {@code meeting.ready}, {@code meeting.failed}, {@code tasks.created}. */
public record WebhookRequest(
        @NotBlank(message = "Informe a URL do webhook.")
        @Size(max = 2000, message = "A URL é muito longa.")
        String url,
        @NotEmpty(message = "Escolha pelo menos um evento.")
        @Size(max = 100, message = "Escolha no máximo 100 eventos.")
        List<@Size(max = 40, message = "O evento pode ter até 40 caracteres.") String> events) {}
