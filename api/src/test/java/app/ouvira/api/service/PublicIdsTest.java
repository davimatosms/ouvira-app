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
    PublicIds ids = new PublicIds(meetings, teams, invites, users, tasks);

    @Test
    void uuidConhecidoViraIdInterno() {
        UUID publico = UUID.randomUUID();
        when(meetings.findIdByPublicId(publico)).thenReturn(Optional.of(42L));
        assertThat(ids.meeting(publico.toString())).isEqualTo(42L);
    }

    @Test
    void numeroAindaValeNaTransicao() {
        assertThat(ids.meeting("7")).isEqualTo(7L);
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
}
