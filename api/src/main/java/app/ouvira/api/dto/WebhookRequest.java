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
        List<String> events) {}
