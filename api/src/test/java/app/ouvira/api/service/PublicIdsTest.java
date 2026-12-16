package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.TeamInviteRepository;
import app.ouvira.api.repository.TeamRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PublicIdsTest {

    MeetingRepository meetings = mock(MeetingRepository.class);
    TeamRepository teams = mock(TeamRepository.class);
    TeamInviteRepository invites = mock(TeamInviteRepository.class);
    AppUserRepository users = mock(AppUserRepository.class);
    app.ouvira.api.repository.TaskRepository tasks = mock(app.ouvira.api.repository.TaskRepository.class);
    app.ouvira.api.repository.BotSessionRepository botSessions = mock(app.ouvira.api.repository.BotSessionRepository.class);
    app.ouvira.api.repository.WebhookEndpointRepository webhooks = mock(app.ouvira.api.repository.WebhookEndpointRepository.class);
    app.ouvira.api.repository.WebhookDeliveryRepository deliveries = mock(app.ouvira.api.repository.WebhookDeliveryRepository.class);
    app.ouvira.api.repository.McpTokenRepository mcpTokens = mock(app.ouvira.api.repository.McpTokenRepository.class);
    app.ouvira.api.repository.CalendarEventRepository calendarEvents = mock(app.ouvira.api.repository.CalendarEventRepository.class);
    PublicIds ids = new PublicIds(meetings, teams, invites, users, tasks, botSessions, webhooks, deliveries, mcpTokens, calendarEvents);

    @Test
    void uuidConhecidoViraIdInterno() {
        UUID publico = UUID.randomUUID();
        when(meetings.findIdByPublicId(publico)).thenReturn(Optional.of(42L));
        assertThat(ids.meeting(publico.toString())).isEqualTo(42L);
    }

    @Test
    void numeroNaoValeMaisDepoisDaTransicao() {
        assertThatThrownBy(() -> ids.meeting("7")).isInstanceOf(NotFoundException.class).hasMessage("Reunião não encontrada.");
        assertThatThrownBy(() -> ids.task("7")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> ids.team("7")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> ids.calendarEvent("7")).isInstanceOf(NotFoundException.class).hasMessage("Evento não encontrado.");
        verify(meetings, never()).findIdByPublicId(any());
    }

    @Test
    void uuidDesconhecidoDa404() {
        when(meetings.findIdByPublicId(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> ids.meeting(UUID.randomUUID().toString()))
                .isInstanceOf(NotFoundException.class).hasMessage("Reunião não encontrada.");
    }

    @Test
    void lixoUuidCurtoENumeroGrandeDao404SemIrAoBanco() {
        for (String raw : new String[] {"abc", "1-2-3-4-5", "", "99999999999999999999", "-1"}) {
            assertThatThrownBy(() -> ids.meeting(raw)).isInstanceOf(NotFoundException.class);
        }
        assertThatThrownBy(() -> ids.meeting(null)).isInstanceOf(NotFoundException.class);
        verify(meetings, never()).findIdByPublicId(any());
    }

    @Test
    void equipeConviteEPessoaUsamOProprioRepositorioEMensagem() {
        UUID publico = UUID.randomUUID();
        when(teams.findIdByPublicId(publico)).thenReturn(Optional.of(5L));
        when(invites.findIdByPublicId(publico)).thenReturn(Optional.of(6L));
        when(users.findIdByPublicId(publico)).thenReturn(Optional.of(7L));
        assertThat(ids.team(publico.toString())).isEqualTo(5L);
        assertThat(ids.invite(publico.toString())).isEqualTo(6L);
        assertThat(ids.user(publico.toString())).isEqualTo(7L);

        assertThatThrownBy(() -> ids.team("x")).hasMessage("Equipe não encontrada.");
        assertThatThrownBy(() -> ids.invite("x")).hasMessage("Convite não encontrado.");
        assertThatThrownBy(() -> ids.user("x")).hasMessage("Essa pessoa não está na equipe.");
        assertThatThrownBy(() -> ids.task("x")).hasMessage("Tarefa não encontrada.");
    }

    @Test
    void roboWebhookEntregaETokenAceitamSoUuid() {
        UUID publico = UUID.randomUUID();
        when(botSessions.findIdByPublicId(publico)).thenReturn(Optional.of(11L));
        when(webhooks.findIdByPublicId(publico)).thenReturn(Optional.of(12L));
        when(deliveries.findIdByPublicId(publico)).thenReturn(Optional.of(13L));
        when(mcpTokens.findIdByPublicId(publico)).thenReturn(Optional.of(14L));
        assertThat(ids.botSession(publico.toString())).isEqualTo(11L);
        assertThat(ids.webhook(publico.toString())).isEqualTo(12L);
        assertThat(ids.webhookDelivery(publico.toString())).isEqualTo(13L);
        assertThat(ids.mcpToken(publico.toString())).isEqualTo(14L);

        // número não vale mais (#235): 404 sem ir ao banco
        assertThatThrownBy(() -> ids.botSession("9")).isInstanceOf(NotFoundException.class).hasMessage("Sessão não encontrada.");
        assertThatThrownBy(() -> ids.webhook("9")).isInstanceOf(NotFoundException.class).hasMessage("Webhook não encontrado.");
        assertThatThrownBy(() -> ids.webhookDelivery("9")).isInstanceOf(NotFoundException.class).hasMessage("Entrega não encontrada.");
        assertThatThrownBy(() -> ids.mcpToken("9")).isInstanceOf(NotFoundException.class).hasMessage("Token não encontrado.");
        verify(botSessions, org.mockito.Mockito.times(1)).findIdByPublicId(any(UUID.class));
    }
}
