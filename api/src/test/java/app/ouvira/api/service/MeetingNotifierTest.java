package app.ouvira.api.service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MeetingNotifierTest {

    AppUserRepository users = mock(AppUserRepository.class);
    EmailSender email = mock(EmailSender.class);
    MeetingNotifier notifier = new MeetingNotifier(users, email, "https://ouvira.app/");

    @Test
    void enviaComTituloELink() {
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("ana@x.com")));
        notifier.meetingReady(1L, 42L, "Daily");
        verify(email).sendMeetingReady("ana@x.com", "Daily", "https://ouvira.app/app/reuniao?id=42");
    }

    @Test
    void ignoraQuemDesligouOAviso() {
        AppUser u = new AppUser("ana@x.com");
        u.setNotifyEmail(false);
        when(users.findById(1L)).thenReturn(Optional.of(u));
        notifier.meetingReady(1L, 42L, "Daily");
        verifyNoInteractions(email);
    }

    @Test
    void falhaNoEnvioNaoPropaga() {
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("ana@x.com")));
        doThrow(new RuntimeException("smtp fora")).when(email).sendMeetingReady(any(), any(), any());
        notifier.meetingReady(1L, 42L, "Daily");
    }
}
