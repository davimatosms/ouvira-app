package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.ParticipantEmailLog;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.ParticipantEmailLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ParticipantMailerTest {

    BotSessionRepository sessions = mock(BotSessionRepository.class);
    CalendarEventRepository events = mock(CalendarEventRepository.class);
    AppUserRepository users = mock(AppUserRepository.class);
    TranscriptLinkService links = mock(TranscriptLinkService.class);
    EmailSuppressionService suppressions = mock(EmailSuppressionService.class);
    ParticipantEmailLogRepository sent = mock(ParticipantEmailLogRepository.class);
    EmailSender email = mock(EmailSender.class);
    Clock clock = Clock.fixed(Instant.parse("2026-12-17T15:00:00Z"), ZoneOffset.UTC);

    BotSession session = mock(BotSession.class);
    CalendarEvent event = mock(CalendarEvent.class);
    AppUser owner = mock(AppUser.class);

    ParticipantMailer mailer(int cap) {
        return new ParticipantMailer(sessions, events, users, links, suppressions, sent, email, new ObjectMapper(), clock,
                true, cap, "America/Sao_Paulo");
    }

    @BeforeEach
    void setUp() {
        when(sessions.findByMeetingId(10L)).thenReturn(List.of(session));
        when(session.getCalendarEventId()).thenReturn(7L);
        when(session.getParticipantsJson()).thenReturn("[\"Davi Matos\",\"Ana Souza\",\"Bruno Lima\"]");
        when(events.findById(7L)).thenReturn(Optional.of(event));
        when(event.getStartsAt()).thenReturn(OffsetDateTime.parse("2026-12-16T15:00:00Z"));
        when(event.getAttendeesJson()).thenReturn("""
                [{"email":"davi@ouvira.app","name":"Davi Matos","self":true},
                 {"email":"Ana.Souza@cliente.com","name":"Ana Souza","self":false},
                 {"email":"bruno@cliente.com","name":"Bruno Lima","self":false},
                 {"email":"carla@cliente.com","name":"Carla Dias","self":false}]""");
        when(users.findById(1L)).thenReturn(Optional.of(owner));
        when(owner.getEmail()).thenReturn("davi@ouvira.app");
        when(links.urlFor(10L)).thenReturn("https://ouvira.app/t/#tok");
        when(suppressions.unsubscribeUrl(anyString())).thenAnswer(i -> "https://api/u?" + i.getArgument(0));
    }

    @Test
    void mandaSoParaQuemEsteveNaReuniaoMenosODono() {
        int n = mailer(200).meetingReady(1L, 10L, "Kickoff");

        assertThat(n).isEqualTo(2);
        verify(email).sendParticipantTranscript(eq("ana.souza@cliente.com"), eq("Kickoff"),
                eq(Instant.parse("2026-12-16T15:00:00Z")), eq("https://ouvira.app/t/#tok"), eq("https://api/u?ana.souza@cliente.com"));
        verify(email).sendParticipantTranscript(eq("bruno@cliente.com"), any(), any(), any(), any());
        verify(email, never()).sendParticipantTranscript(eq("carla@cliente.com"), any(), any(), any(), any());
        verify(email, never()).sendParticipantTranscript(eq("davi@ouvira.app"), any(), any(), any(), any());
        verify(sent, times(2)).save(any(ParticipantEmailLog.class));
    }

    @Test
    void pulaDescadastradoEQuemJaRecebeu() {
        when(suppressions.isSuppressed("ana.souza@cliente.com")).thenReturn(true);
        when(sent.existsById(new ParticipantEmailLog.Key(10L, EmailSuppressionService.hash("bruno@cliente.com")))).thenReturn(true);

        assertThat(mailer(200).meetingReady(1L, 10L, "Kickoff")).isZero();
        verifyNoInteractions(email);
    }

    @Test
    void paraNoLimiteDoDia() {
        when(sent.countBySentAtAfter(OffsetDateTime.parse("2026-12-17T00:00-03:00"))).thenReturn(199L);
        assertThat(mailer(200).meetingReady(1L, 10L, "Kickoff")).isEqualTo(1);
    }

    @Test
    void semListaDoRoboOuSemAgendaNinguemRecebe() {
        when(session.getParticipantsJson()).thenReturn(null);
        assertThat(mailer(200).meetingReady(1L, 10L, "Kickoff")).isZero();
        when(session.getParticipantsJson()).thenReturn("[\"Ana Souza\"]");
        when(session.getCalendarEventId()).thenReturn(null);
        assertThat(mailer(200).meetingReady(1L, 10L, "Kickoff")).isZero();
        verifyNoInteractions(email);
    }

    @Test
    void enviarAgoraSemAgendaUsaOsEmailsInformados() {
        when(session.getCalendarEventId()).thenReturn(null);
        when(session.getStartsAt()).thenReturn(OffsetDateTime.parse("2026-12-17T14:00:00Z"));
        when(session.getInvitedJson()).thenReturn("""
                [{"email":"ana.souza@cliente.com","name":null,"self":false},
                 {"email":"carla@cliente.com","name":null,"self":false}]""");

        int n = mailer(200).meetingReady(1L, 10L, "Reunião no Google Meet");

        assertThat(n).isEqualTo(1);   // Ana foi vista (casa pelo e-mail); Carla não estava na reunião
        verify(email).sendParticipantTranscript(eq("ana.souza@cliente.com"), eq("Reunião no Google Meet"),
                eq(Instant.parse("2026-12-17T14:00:00Z")), any(), any());
        verify(email, never()).sendParticipantTranscript(eq("carla@cliente.com"), any(), any(), any(), any());
        verifyNoInteractions(events);
    }

    @Test
    void falhaNoEnvioNaoDerrubaOJob() {
        doThrow(new RuntimeException("smtp fora")).when(email).sendParticipantTranscript(any(), any(), any(), any(), any());
        assertThat(mailer(200).meetingReady(1L, 10L, "Kickoff")).isZero();
    }
}
