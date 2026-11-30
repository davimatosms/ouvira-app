package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.TaskRequest;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.TaskRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TaskServiceTest {

    TaskRepository tasks = mock(TaskRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService(tasks, meetings);
    }

    @Test
    void criaTarefaNaReuniaoDoUsuario() {
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(new Meeting(1L, "Daily", "daily", "upload")));
        when(tasks.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        TaskResponse r = service.create(1L, 10L, new TaskRequest(" Enviar ata ", "Ana", null));

        assertEquals("Enviar ata", r.text());
        assertEquals("Ana", r.owner());
        assertEquals("Daily", r.meetingTitle());
        assertFalse(r.done());
    }

    @Test
    void naoCriaEmReuniaoDeOutraPessoa() {
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.create(2L, 10L, new TaskRequest("x", null, null)));
        verify(tasks, never()).save(any());
    }

    @Test
    void listaSemFiltroEComFiltro() {
        when(tasks.findAllByOwner(1L)).thenReturn(List.of());
        when(tasks.findAllByOwnerAndDone(1L, true)).thenReturn(List.of());
        assertTrue(service.list(1L, null).isEmpty());
        assertTrue(service.list(1L, true).isEmpty());
        verify(tasks).findAllByOwner(1L);
        verify(tasks).findAllByOwnerAndDone(1L, true);
    }

    @Test
    void marcaComoFeita() {
        Task t = new Task(10L, "Ana", "Fazer X", null, 5000);
        when(tasks.findByIdAndOwner(3L, 1L)).thenReturn(Optional.of(t));
        when(meetings.findById(10L)).thenReturn(Optional.of(new Meeting(1L, "Daily", "daily", "upload")));

        TaskResponse r = service.setDone(1L, 3L, true);

        assertTrue(r.done());
        assertEquals(5, r.startSec());
    }

    @Test
    void tarefaDeOutraPessoaDa404() {
        when(tasks.findByIdAndOwner(3L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.setDone(2L, 3L, true));
    }
}
