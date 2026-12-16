package app.ouvira.api.dto;

import jakarta.validation.constraints.Size;
import java.util.List;

/** Edita um webhook; campos nulos ficam como estão. {@code active=true} reativa e zera as falhas. */
public record WebhookUpdateRequest(
        @Size(max = 2000, message = "A URL é muito longa.")
        String url,
        @Size(max = 100, message = "Escolha no máximo 100 eventos.")
        List<@Size(max = 40, message = "O evento pode ter até 40 caracteres.") String> events,
        Boolean active) {}
