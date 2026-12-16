package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record WaitlistRequest(
        @NotBlank(message = "Informe seu e-mail.")
        @Size(max = 254, message = "Esse e-mail é longo demais.")
        @Email(message = "Esse e-mail não parece válido.")
        @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s.]{2,}$", message = "Esse e-mail não parece válido.")
        String email,
        @Size(max = 50, message = "Origem inválida.")
        String source,
        @Size(max = 100, message = "Origem inválida.")
        String utmMedium,
        @Size(max = 100, message = "Origem inválida.")
        String utmCampaign,
        @Size(max = 255, message = "Origem inválida.")
        String referrer,
        @Size(max = 40, message = "Código de indicação inválido.")
        String ref,
        @Size(max = 2048, message = "Verificação inválida.")
        String turnstileToken) {}
