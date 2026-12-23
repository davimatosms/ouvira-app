package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.InvalidUploadException;
import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.provider.AudioConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;

class UploadServiceTest {

    AudioStorage storage = mock(AudioStorage.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    JobQueueRepository jobs = mock(JobQueueRepository.class);
    UsageService usage = mock(UsageService.class);
    AudioConverter converter = mock(AudioConverter.class);
    QueueService queue = mock(QueueService.class);
    PlanService plans = mock(PlanService.class);
    UploadService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new UploadService(storage, meetings, jobs, usage, queue, mock(PlatformTransactionManager.class), converter, plans, mock(BotReservations.class), 120);
        when(plans.monthlyMinutes(anyLong())).thenReturn(600);
        when(storage.save(any(), anyString())).thenReturn("abc.mp3");
        when(meetings.save(any(Meeting.class))).thenAnswer(i -> i.getArgument(0));
        when(jobs.save(any(Job.class))).thenAnswer(i -> i.getArgument(0));
        when(queue.info(any(), any())).thenReturn(new QueueResponse(new java.util.UUID(0, 1L), "QUEUED", 1, "em alguns minutos"));
    }

    private static MockMultipartFile file(String name, String mime) {
        return new MockMultipartFile("file", name, mime, new byte[] {1, 2, 3});
    }

    @Test
    void salvaAudioECriaReuniaoEJob() {
        QueueResponse r = service.upload(1L, file("daily.mp3", "audio/mpeg"), "Daily", "daily", "upload");

        assertEquals("QUEUED", r.status());
        ArgumentCaptor<Meeting> m = ArgumentCaptor.forClass(Meeting.class);
        verify(meetings).save(m.capture());
        assertEquals(1L, m.getValue().getOwnerId());
        assertEquals("Daily", m.getValue().getTitle());
        assertEquals("daily", m.getValue().getType());
        ArgumentCaptor<Job> j = ArgumentCaptor.forClass(Job.class);
        verify(jobs).save(j.capture());
        assertEquals("abc.mp3", j.getValue().getAudioPath());
    }

    @Test
    void tituloPadraoVemDoNomeDoArquivo() {
        service.upload(1L, file("reuniao final.m4a", "audio/x-m4a"), null, null, null);
        ArgumentCaptor<Meeting> m = ArgumentCaptor.forClass(Meeting.class);
        verify(meetings).save(m.capture());
        assertEquals("reuniao final", m.getValue().getTitle());
        assertEquals("geral", m.getValue().getType());
        assertEquals("upload", m.getValue().getSource());
    }

    @Test
    void rejeitaExtensaoInvalida() {
        assertThrows(InvalidUploadException.class,
                () -> service.upload(1L, file("virus.exe", "audio/mpeg"), null, null, null));
        verifyNoInteractions(storage);
    }

    @Test
    void rejeitaMimeInvalido() {
        assertThrows(InvalidUploadException.class,
                () -> service.upload(1L, file("a.mp3", "text/html"), null, null, null));
    }

    @Test
    void rejeitaTipoEOrigemInvalidos() {
        assertThrows(InvalidUploadException.class,
                () -> service.upload(1L, file("a.mp3", "audio/mpeg"), null, "outro", null));
        assertThrows(InvalidUploadException.class,
                () -> service.upload(1L, file("a.mp3", "audio/mpeg"), null, null, "web"));
    }

    @Test
    void rejeitaArquivoVazio() {
        assertThrows(InvalidUploadException.class,
                () -> service.upload(1L, new MockMultipartFile("file", "a.mp3", "audio/mpeg", new byte[0]), null, null, null));
    }

    @Test
    void bloqueiaQuandoPassaDoLimiteMensal() {
        when(usage.secondsUsedThisMonth(1L)).thenReturn(600L * 60);
        assertThrows(QuotaExceededException.class,
                () -> service.upload(1L, file("a.mp3", "audio/mpeg"), null, null, null));
        verifyNoInteractions(storage);
    }

    @Test
    void audioDoRoboNuncaEDescartadoPorCota() {
        when(usage.secondsUsedThisMonth(1L)).thenReturn(600L * 60);
        when(usage.secondsEnqueuedToday(1L)).thenReturn(120L * 60);
        when(converter.durationSec(any())).thenReturn(3600);

        assertEquals("QUEUED", service.uploadFromBot(1L, file("a.ogg", "audio/ogg"), "Daily", "bot_meet").status());
        verify(storage, never()).delete(anyString());
        // o upload comum, na mesma conta, continua recusado
        assertThrows(QuotaExceededException.class,
                () -> service.upload(1L, file("a.mp3", "audio/mpeg"), null, null, null));
    }

    @Test
    void apagaOAudioSeOBancoFalhar() {
        when(meetings.save(any(Meeting.class))).thenThrow(new IllegalStateException("banco fora"));
        assertThrows(IllegalStateException.class,
                () -> service.upload(1L, file("a.mp3", "audio/mpeg"), null, null, null));
        verify(storage).delete("abc.mp3");
    }

    @Test
    void tetoDiarioPorUsuarioDa403ApagaOAudio() {
        when(converter.durationSec(any())).thenReturn(3600);
        when(usage.secondsEnqueuedToday(1L)).thenReturn(4000L); // 4000 + 3600 > 7200
        QuotaExceededException e = assertThrows(QuotaExceededException.class,
                () -> service.upload(1L, file("a.mp3", "audio/mpeg"), "A", "geral", "upload"));
        assertTrue(e.getMessage().contains("limite diário de 120 minutos"));
        verify(storage).delete("abc.mp3");
        verifyNoInteractions(meetings);
    }

    @Test
    void duracaoMedidaFicaNoJob() {
        when(converter.durationSec(any())).thenReturn(600);
        service.upload(1L, file("a.mp3", "audio/mpeg"), "A", "geral", "upload");
        ArgumentCaptor<Job> j = ArgumentCaptor.forClass(Job.class);
        verify(jobs).save(j.capture());
        assertEquals(600, j.getValue().getAudioSeconds());
    }
}
