package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.repository.MeetingRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PublicIdsTest {

    MeetingRepository meetings = mock(MeetingRepository.class);
    PublicIds ids = new PublicIds(meetings);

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
}
