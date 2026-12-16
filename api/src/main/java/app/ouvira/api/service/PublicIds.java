package app.ouvira.api.service;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.McpTokenRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.TaskRepository;
import app.ouvira.api.repository.TeamInviteRepository;
import app.ouvira.api.repository.TeamRepository;
import app.ouvira.api.repository.WebhookDeliveryRepository;
import app.ouvira.api.repository.WebhookEndpointRepository;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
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
    private final TeamRepository teams;
    private final TeamInviteRepository invites;
    private final AppUserRepository users;
    private final TaskRepository tasks;
    private final BotSessionRepository botSessions;
    private final WebhookEndpointRepository webhooks;
    private final WebhookDeliveryRepository deliveries;
    private final McpTokenRepository mcpTokens;

    public PublicIds(MeetingRepository meetings, TeamRepository teams, TeamInviteRepository invites,
                     AppUserRepository users, TaskRepository tasks, BotSessionRepository botSessions,
                     WebhookEndpointRepository webhooks, WebhookDeliveryRepository deliveries, McpTokenRepository mcpTokens) {
        this.botSessions = botSessions;
        this.webhooks = webhooks;
        this.deliveries = deliveries;
        this.mcpTokens = mcpTokens;
        this.tasks = tasks;
        this.meetings = meetings;
        this.teams = teams;
        this.invites = invites;
        this.users = users;
    }

    /** Chave interna da reunião; id inválido ou desconhecido = 404, igual a uma reunião de outra pessoa. */
    public long meeting(String raw) {
        return resolve(raw, meetings::findIdByPublicId, "Reunião não encontrada.");
    }

    /** Chave interna da equipe; id inválido ou desconhecido = 404, igual a uma equipe da qual não se é membro. */
    public long team(String raw) {
        return resolve(raw, teams::findIdByPublicId, "Equipe não encontrada.");
    }

    public long invite(String raw) {
        return resolve(raw, invites::findIdByPublicId, "Convite não encontrado.");
    }

    /** Membro da equipe: usuário desconhecido = 404 com a mesma mensagem de quem não está na equipe. */
    public long user(String raw) {
        return resolve(raw, users::findIdByPublicId, "Essa pessoa não está na equipe.");
    }

    public long task(String raw) {
        return resolve(raw, tasks::findIdByPublicId, "Tarefa não encontrada.");
    }

    // Robô, webhooks e tokens do MCP (#235): só o UUID. Esses ids nunca saíram em links nem na extensão,
    // então não há transição; número dá 404 como um id desconhecido.

    public long botSession(String raw) {
        return strict(raw, botSessions::findIdByPublicId, "Sessão não encontrada.");
    }

    public long webhook(String raw) {
        return strict(raw, webhooks::findIdByPublicId, "Webhook não encontrado.");
    }

    public long webhookDelivery(String raw) {
        return strict(raw, deliveries::findIdByPublicId, "Entrega não encontrada.");
    }

    public long mcpToken(String raw) {
        return strict(raw, mcpTokens::findIdByPublicId, "Token não encontrado.");
    }

    private static long strict(String raw, Function<UUID, Optional<Long>> lookup, String notFound) {
        return lookup.apply(parse(raw, notFound)).orElseThrow(() -> new NotFoundException(notFound));
    }

    private static long resolve(String raw, Function<UUID, Optional<Long>> lookup, String notFound) {
        if (raw != null && !raw.isEmpty() && raw.length() <= 18 && raw.chars().allMatch(Character::isDigit)) {
            return Long.parseLong(raw);
        }
        return lookup.apply(parse(raw, notFound)).orElseThrow(() -> new NotFoundException(notFound));
    }

    private static UUID parse(String raw, String notFound) {
        // UUID.fromString aceita formas curtas ("1-2-3-4-5"); só vale o formato completo
        if (raw == null || raw.length() != 36) {
            throw new NotFoundException(notFound);
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw new NotFoundException(notFound);
        }
    }
}
