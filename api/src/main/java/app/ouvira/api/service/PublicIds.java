package app.ouvira.api.service;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.repository.MeetingRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Traduz o id público (UUID) que sai na API para a chave interna (#161). Só traduz: quem pode ver o quê
 * continua sendo conferido nos serviços (reunião de outra pessoa dá 404 do mesmo jeito).
 *
 * <p>Transição: enquanto o site, a extensão e o MCP migram para o UUID, um id numérico ainda é aceito.
 * Sai na última parte do #161.
 */
@Component
public class PublicIds {

    private final MeetingRepository meetings;

    public PublicIds(MeetingRepository meetings) {
        this.meetings = meetings;
    }

    /** Chave interna da reunião; id inválido ou desconhecido = 404, igual a uma reunião de outra pessoa. */
    public long meeting(String raw) {
        if (raw != null && !raw.isEmpty() && raw.length() <= 18 && raw.chars().allMatch(Character::isDigit)) {
            return Long.parseLong(raw);
        }
        UUID publicId = parse(raw);
        return meetings.findIdByPublicId(publicId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
    }

    private static UUID parse(String raw) {
        // UUID.fromString aceita formas curtas ("1-2-3-4-5"); só vale o formato completo
        if (raw == null || raw.length() != 36) {
            throw new NotFoundException("Reunião não encontrada.");
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new NotFoundException("Reunião não encontrada.");
        }
    }
}
