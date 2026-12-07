package app.ouvira.api.dto;

import jakarta.validation.constraints.Size;
import java.util.List;

/** Edita um webhook; campos nulos ficam como estão. {@code active=true} reativa e zera as falhas. */
public record WebhookUpdateRequest(
        @Size(max = 2000, message = "A URL é muito longa.")
        String url,
        List<String> events,
        Boolean active) {}
