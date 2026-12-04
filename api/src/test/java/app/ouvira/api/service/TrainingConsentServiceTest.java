package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.TrainingConsentResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.TrainingConsentEvent;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.TrainingConsentEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TrainingConsentServiceTest {

    static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    AppUserRepository users = mock(AppUserRepository.class);
    TrainingConsentEventRepository events = mock(TrainingConsentEventRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    TrainingConsentService service =
            new TrainingConsentService(users, events, meetings, Clock.fixed(NOW, ZoneOffset.UTC), "v1");
    AppUser user = new AppUser("ana@x.com");

    TrainingConsentServiceTest() {
        when(users.findById(1L)).thenReturn(Optional.of(user));
    }

    @Test
    void padraoEDesligado() {
        TrainingConsentResponse r = service.get(1L);
        assertFalse(r.accepted());
        assertNull(r.acceptedAt());
        assertNull(r.version());
        assertEquals("v1", r.currentVersion());
    }

    @Test
    void aceitarGravaDataVersaoEHistorico() {
        TrainingConsentResponse r = service.set(1L, true, "v1");

        assertTrue(r.accepted());
        assertEquals(NOW, r.acceptedAt());
        assertEquals("v1", r.version());
        ArgumentCaptor<TrainingConsentEvent> ev = ArgumentCaptor.forClass(TrainingConsentEvent.class);
        verify(events).save(ev.capture());
        assertEquals(TrainingConsentEvent.ACCEPTED, ev.getValue().getAction());
        assertEquals("v1", ev.getValue().getVersion());
    }

    @Test
    void aceitarComVersaoErradaOuSemVersaoRecusa() {
        assertThrows(BadRequestException.class, () -> service.set(1L, true, "antiga"));
        assertThrows(BadRequestException.class, () -> service.set(1L, true, null));
        assertFalse(user.hasTrainingConsent());
        verifyNoInteractions(events);
    }

    @Test
    void aceitarDeNovoNaoDuplicaOHistorico() {
        service.set(1L, true, "v1");
        service.set(1L, true, "v1");
        verify(events, times(1)).save(any());
    }

    @Test
    void revogarLimpaMarcaReunioesERegistraHistorico() {
        service.set(1L, true, "v1");
        Meeting m1 = new Meeting(1L, "a", "geral", "upload");
        Meeting m2 = new Meeting(1L, "b", "geral", "upload");
        when(meetings.findByOwnerId(1L)).thenReturn(List.of(m1, m2));

        TrainingConsentResponse r = service.set(1L, false, null);

        assertFalse(r.accepted());
        assertNull(r.acceptedAt());
        assertNotNull(m1.getTrainingExcludedAt());
        assertNotNull(m2.getTrainingExcludedAt());
        ArgumentCaptor<TrainingConsentEvent> ev = ArgumentCaptor.forClass(TrainingConsentEvent.class);
        verify(events, times(2)).save(ev.capture());
        assertEquals(TrainingConsentEvent.REVOKED, ev.getAllValues().get(1).getAction());
        assertEquals("v1", ev.getAllValues().get(1).getVersion());
    }

    @Test
    void revogarSemAceiteNaoFazNada() {
        service.set(1L, false, null);
        verifyNoInteractions(events);
        verifyNoInteractions(meetings);
    }
}
