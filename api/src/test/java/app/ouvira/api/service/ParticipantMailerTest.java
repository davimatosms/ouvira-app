package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.ParticipantEmailResult;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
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
    MeetingAccess access = mock(MeetingAccess.class);
    Clock clock = Clock.fixed(Instant.parse("2026-12-17T15:00:00Z"), ZoneOffset.UTC);

    BotSession session = mock(BotSession.class);
    CalendarEvent event = mock(CalendarEvent.class);
    AppUser owner = mock(AppUser.class);

    ParticipantMailer mailer(int cap) {
        return new ParticipantMailer(access, sessions, events, users, links, suppressions, sent, email, new ObjectMapper(), clock,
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

    // ----- envio manual em reunião sem robô (#503)

    Meeting semRobo(String status) {
        Meeting m = mock(Meeting.class);
        when(m.getId()).thenReturn(20L);
        when(m.getTitle()).thenReturn("Áudio importado");
        when(m.getStatus()).thenReturn(status);
        when(access.owned(1L, 20L)).thenReturn(m);
        when(links.urlFor(20L)).thenReturn("https://ouvira.app/t/#vinte");
        return m;
    }

    @Test
    void envioManualNormalizaNaoRepeteENaoMandaAoDono() {
        semRobo(Meeting.DONE);

        var r = mailer(200).sendManually(1L, 20L, List.of(" Ana@Cliente.com", "ana@cliente.com", "davi@ouvira.app", "bruno@cliente.com"));

        assertThat(r).isEqualTo(new ParticipantEmailResult(2, 1, null));
        verify(email).sendParticipantTranscript(eq("ana@cliente.com"), eq("Áudio importado"),
                isNull(), eq("https://ouvira.app/t/#vinte"), any());
        verify(email).sendParticipantTranscript(eq("bruno@cliente.com"), any(), any(), any(), any());
        verifyNoMoreInteractions(email);
    }

    @Test
    void envioManualNaoReenviaAQuemJaRecebeu() {
        semRobo(Meeting.DONE);
        when(sent.existsById(new ParticipantEmailLog.Key(20L, EmailSuppressionService.hash("ana@cliente.com")))).thenReturn(true);

        assertThat(mailer(200).sendManually(1L, 20L, List.of("ana@cliente.com"))).isEqualTo(new ParticipantEmailResult(0, 1, null));
        verifyNoInteractions(email);
    }

    @Test
    void descadastradoNaoRecebeMasContaComoOsOutros() {
        semRobo(Meeting.DONE);
        when(suppressions.isSuppressed("ana@cliente.com")).thenReturn(true);

        assertThat(mailer(200).sendManually(1L, 20L, List.of("ana@cliente.com"))).isEqualTo(new ParticipantEmailResult(1, 0, null));
        verifyNoInteractions(email);
        verify(links, never()).urlFor(20L);
        verify(sent).save(any(ParticipantEmailLog.class));
    }

    @Test
    void envioManualRespeitaOTetoDoDiaEODaReuniao() {
        semRobo(Meeting.DONE);
        when(sent.countBySentAtAfter(any())).thenReturn(199L);
        assertThat(mailer(200).sendManually(1L, 20L, List.of("a@x.com", "b@x.com"))).isEqualTo(new ParticipantEmailResult(1, 1, "DAY"));

        when(sent.countBySentAtAfter(any())).thenReturn(0L);
        when(sent.countByIdMeetingId(20L)).thenReturn(50L);
        assertThat(mailer(200).sendManually(1L, 20L, List.of("c@x.com"))).isEqualTo(new ParticipantEmailResult(0, 1, "MEETING"));
    }

    @Test
    void falhaDeUmEnvioNaoImpedeOsOutros() {
        semRobo(Meeting.DONE);
        doThrow(new RuntimeException("smtp")).when(email).sendParticipantTranscript(eq("a@x.com"), any(), any(), any(), any());

        assertThat(mailer(200).sendManually(1L, 20L, List.of("a@x.com", "b@x.com"))).isEqualTo(new ParticipantEmailResult(1, 1, null));
        verify(sent, times(1)).save(any(ParticipantEmailLog.class));
    }

    @Test
    void reuniaoDeOutraPessoaRespondeComoInexistente() {
        when(access.owned(2L, 20L)).thenThrow(new NotFoundException("Reunião não encontrada."));

        assertThatThrownBy(() -> mailer(200).sendManually(2L, 20L, List.of("a@x.com"))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> mailer(200).canSendManually(2L, 20L)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(email);
    }

    @Test
    void soReuniaoProntaESemRobo() {
        Meeting m = semRobo("PROCESSING");
        assertThat(mailer(200).canSendManually(1L, 20L)).isFalse();
        assertThatThrownBy(() -> mailer(200).sendManually(1L, 20L, List.of("a@x.com"))).isInstanceOf(ConflictException.class);

        when(m.getStatus()).thenReturn(Meeting.DONE);
        assertThat(mailer(200).canSendManually(1L, 20L)).isTrue();
        when(sessions.findByMeetingId(20L)).thenReturn(List.of(session));
        assertThat(mailer(200).canSendManually(1L, 20L)).isFalse();
        assertThatThrownBy(() -> mailer(200).sendManually(1L, 20L, List.of("a@x.com"))).isInstanceOf(ConflictException.class);
        verifyNoInteractions(email);
    }

    @Test
    void tetoPorPessoaSomaAsReunioes() {
        semRobo(Meeting.DONE);
        when(sent.countManualByOwnerSince(eq(1L), any())).thenReturn(49L); // usados em outra reunião

        assertThat(mailer(200).sendManually(1L, 20L, List.of("a@x.com", "b@x.com")))
                .isEqualTo(new ParticipantEmailResult(1, 1, "DAY"));
    }

    @Test
    void apagarAReuniaoNaoDevolveOTetoDoDia() {
        semRobo(Meeting.DONE);
        Meeting outra = mock(Meeting.class);
        when(outra.getStatus()).thenReturn(Meeting.DONE);
        when(outra.getId()).thenReturn(21L);
        when(access.owned(1L, 21L)).thenReturn(outra);
        ParticipantMailer mailer = mailer(200);
        List<String> quarenta = java.util.stream.IntStream.range(0, 40).mapToObj(i -> "p" + i + "@x.com").toList();
        List<String> vinte = java.util.stream.IntStream.range(0, 20).mapToObj(i -> "q" + i + "@x.com").toList();

        assertThat(mailer.sendManually(1L, 20L, quarenta).sent()).isEqualTo(40);
        // a contagem no banco voltou a zero (mock), como depois de apagar a primeira reunião
        assertThat(mailer.sendManually(1L, 21L, vinte)).isEqualTo(new ParticipantEmailResult(10, 10, "DAY"));
    }
}
