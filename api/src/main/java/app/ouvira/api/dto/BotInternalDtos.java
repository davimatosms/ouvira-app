package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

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

    /** Nomes que o robô viu na reunião (painel de pessoas), sem o próprio robô. Usado no e-mail aos participantes (#317). */
    public record Participants(
            @NotNull(message = "Informe a lista de participantes.")
            @Size(max = 300, message = "A lista pode ter até 300 participantes.")
            List<@Size(max = 200, message = "Cada nome pode ter até 200 caracteres.") String> names) {}

    /** Um trecho em que o Meet mostrou alguém falando, em ms desde o início do áudio (#443). */
    public record SpeakerTurn(
            @NotNull(message = "Informe o nome.") @Size(max = 200, message = "Cada nome pode ter até 200 caracteres.") String name,
            @jakarta.validation.constraints.PositiveOrZero long startMs,
            @jakarta.validation.constraints.PositiveOrZero long endMs) {}

    /** Linha do tempo de quem falou, lida das legendas do Meet. Substitui a anterior da sessão (#443). */
    public record Speakers(
            @NotNull(message = "Informe a lista de trechos.")
            @Size(max = 20000, message = "A lista pode ter até 20000 trechos.")
            List<@NotNull @jakarta.validation.Valid SpeakerTurn> turns) {}
}
