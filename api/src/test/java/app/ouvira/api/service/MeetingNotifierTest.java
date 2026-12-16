package app.ouvira.api.service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MeetingNotifierTest {

    AppUserRepository users = mock(AppUserRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    EmailSender email = mock(EmailSender.class);
    static final java.util.UUID PID = java.util.UUID.fromString("5f0c2a8e-1b7d-4c3e-9a61-2d4f8b0e7c11");
    MeetingNotifier notifier = new MeetingNotifier(users, summaries, tasks, email, "https://ouvira.app/");

    @Test
    void recapitulacaoLevaResumoDecisoesTarefasELink() {
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("ana@x.com")));
        Summary s = new Summary(42L, "Resumo **bom**", List.of("Manter a data"), "m");
        s.replace("Resumo **bom**", List.of("Manter a data"), List.of(new MeetingSummary.Topic("T", 0, 5)),
                List.of("Quem avisa o suporte?"), "m");
        when(summaries.findById(42L)).thenReturn(Optional.of(s));
        when(tasks.findByMeetingIdOrderByIdAsc(42L)).thenReturn(List.of(
                new Task(42L, "Ana", "Fechar a documentação", LocalDate.of(2026, 12, 11), null)));

        notifier.meetingReady(1L, 42L, PID, "Daily");

        ArgumentCaptor<MeetingRecap> recap = ArgumentCaptor.forClass(MeetingRecap.class);
        verify(email).sendMeetingRecap(eq("ana@x.com"), recap.capture());
        verify(email, never()).sendMeetingReady(any(), any(), any());
        MeetingRecap r = recap.getValue();
        assertEquals("Daily", r.title());
        assertEquals("https://ouvira.app/app/reuniao?id=" + PID, r.link());
        assertEquals("Resumo **bom**", r.summaryMd());
        assertEquals(List.of("Manter a data"), r.decisions());
        assertEquals(new MeetingRecap.Task("Fechar a documentação", "Ana", "2026-12-11"), r.tasks().get(0));
        assertEquals(List.of("Quem avisa o suporte?"), r.openQuestions());
    }

    @Test
    void semRecapitulacaoUsaOAvisoSimplesSeNotificacaoLigada() {
        AppUser u = new AppUser("ana@x.com");
        u.setRecapEmail(false);
        when(users.findById(1L)).thenReturn(Optional.of(u));
        notifier.meetingReady(1L, 42L, PID, "Daily");
        verify(email).sendMeetingReady("ana@x.com", "Daily", "https://ouvira.app/app/reuniao?id=" + PID);
        verify(email, never()).sendMeetingRecap(any(), any());
    }

    @Test
    void ignoraQuemDesligouTudo() {
        AppUser u = new AppUser("ana@x.com");
        u.setRecapEmail(false);
        u.setNotifyEmail(false);
        when(users.findById(1L)).thenReturn(Optional.of(u));
        notifier.meetingReady(1L, 42L, PID, "Daily");
        verifyNoInteractions(email);
    }

    @Test
    void falhaNoEnvioNaoPropaga() {
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("ana@x.com")));
        doThrow(new RuntimeException("smtp fora")).when(email).sendMeetingRecap(any(), any());
        notifier.meetingReady(1L, 42L, PID, "Daily");
    }
}
