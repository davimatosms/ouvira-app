package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/** Contratos entre a API e o serviço {@code bot/} (rotas {@code /api/internal/bot}, com o header X-Bot-Token). */
public final class BotInternalDtos {

    private BotInternalDtos() {}

    /** Uma sessão que o robô deve assumir agora. */
    public record Claim(Long sessionId, String platform, String meetingUrl, String botName, String title,
                        OffsetDateTime endsAt, int maxMinutes, int admitTimeoutMinutes) {}

    /** O robô informa onde está. {@code status}: ENTRANDO, SALA_DE_ESPERA, GRAVANDO, NAO_ADMITIDO, REMOVIDO ou ERRO. */
    public record StatusReport(
            @NotBlank(message = "Informe o status do robô.")
            @Size(max = 30, message = "O status do robô pode ter até 30 caracteres.") String status,
            @Size(max = 500, message = "O detalhe pode ter até 500 caracteres.") String detail) {}

    /** {@code stop}: a pessoa tirou o robô (ou a sessão acabou); o robô deve sair e descartar o que gravou. */
    public record Ack(boolean stop) {}

    public record AudioReceipt(Long meetingId) {}
}
