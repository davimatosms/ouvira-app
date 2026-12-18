package app.ouvira.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * "Enviar robô agora". participantEmails é opcional (#317): quem estiver nessa lista e o robô vir na reunião
 * recebe a transcrição por e-mail, como acontece com os convidados de uma reunião da agenda.
 */
public record BotJoinRequest(
        @NotBlank(message = "Informe o link da reunião.")
        @Size(max = 2000, message = "O link da reunião pode ter até 2000 caracteres.") String meetingUrl,
        @Size(max = 50, message = "Informe até 50 e-mails de participantes.")
        List<@NotBlank(message = "Um dos e-mails está vazio.")
             @Email(message = "Um dos e-mails de participantes não é válido.")
             @Size(max = 254, message = "Um dos e-mails de participantes é longo demais.") String> participantEmails) {

    public BotJoinRequest(String meetingUrl) {
        this(meetingUrl, null);
    }
}
