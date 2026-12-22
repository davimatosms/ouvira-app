package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** "Enviar transcrição" numa reunião sem robô (#503). Mesmos limites do "Enviar robô agora" ({@link BotJoinRequest}). */
public record ParticipantEmailRequest(
        @NotEmpty(message = "Informe pelo menos um e-mail.")
        @Size(max = 50, message = "Informe até 50 e-mails de participantes.")
        List<@NotBlank(message = "Um dos e-mails está vazio.")
             @Email(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}", message = "Um dos e-mails de participantes não é válido.")
             @Size(max = 254, message = "Um dos e-mails de participantes é longo demais.") String> emails) {}
