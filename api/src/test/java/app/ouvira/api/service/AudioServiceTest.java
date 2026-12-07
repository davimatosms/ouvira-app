package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AudioServiceTest {

    static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    MeetingRepository meetings = mock(MeetingRepository.class);
    JobQueueRepository jobs = mock(JobQueueRepository.class);
    AudioStorage storage = mock(AudioStorage.class);
    PlanService plans = mock(PlanService.class);
    AppUserRepository users = mock(AppUserRepository.class);
    AudioService service = new AudioService(meetings, jobs, storage, clock, new MeetingAccess(meetings), plans, users);

    @org.junit.jupiter.api.BeforeEach
    void paidByDefault() {
        // os testes antigos valem para plano pago; o plano Grátis tem testes próprios mais abaixo
        when(plans.has(anyLong(), any())).thenReturn(true);
    }

    Meeting meetingWithAudio(OffsetDateTime expires) {
        Meeting m = new Meeting(1L, "Daily", "daily", "upload");
        m.attachAudio("a.ogg", 1234, "audio/ogg", expires);
        return m;
    }

    OffsetDateTime inDays(int days) {
        return OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC).plusDays(days);
    }

    @Test
    void abreOAudioDoDono() {
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(meetingWithAudio(inDays(30))));
        when(storage.exists("a.ogg")).thenReturn(true);
        when(storage.resolve("a.ogg")).thenReturn(Path.of("/tmp/a.ogg"));

        AudioService.AudioFile file = service.open(1L, 10L);

        assertEquals("audio/ogg", file.contentType());
        assertEquals(1234, file.sizeBytes());
        assertEquals(Path.of("/tmp/a.ogg"), file.path());
    }

    @Test
    void outraPessoaRecebe404() {
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.open(2L, 10L));
        assertThrows(NotFoundException.class, () -> service.delete(2L, 10L));
        verifyNoInteractions(storage);
    }

    @Test
    void semAudioOuVencidoRetorna404() {
        Meeting semAudio = new Meeting(1L, "x", "geral", "upload");
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(semAudio));
        assertThrows(NotFoundException.class, () -> service.open(1L, 10L));

        when(meetings.findByIdAndOwnerId(11L, 1L)).thenReturn(Optional.of(meetingWithAudio(inDays(-1))));
        when(storage.exists("a.ogg")).thenReturn(true);
        assertThrows(NotFoundException.class, () -> service.open(1L, 11L));
    }

    @Test
    void arquivoSumidoDoDiscoRetorna404() {
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(meetingWithAudio(inDays(30))));
        when(storage.exists("a.ogg")).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.open(1L, 10L));
    }

    @Test
    void apagarRemoveArquivoELimpaOsCampos() {
        Meeting m = meetingWithAudio(inDays(30));
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));

        service.delete(1L, 10L);

        verify(storage).delete("a.ogg");
        assertNull(m.getAudioPath());
        assertNull(m.getAudioExpiresAt());
        assertFalse(m.hasAudio(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC)));
    }

    @Test
    void apagarSemAudioRetorna404() {
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(new Meeting(1L, "x", "geral", "upload")));
        assertThrows(NotFoundException.class, () -> service.delete(1L, 10L));
    }

    @Test
    void jobDiarioApagaSoOsVencidos() {
        Meeting vencido = meetingWithAudio(inDays(-2));
        when(meetings.findByAudioPathIsNotNullAndAudioExpiresAtBefore(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC)))
                .thenReturn(List.of(vencido));

        assertEquals(1, service.purgeExpired());

        verify(storage).delete("a.ogg");
        assertNull(vencido.getAudioPath());
    }

    @Test
    void jobDiarioNaoQuebraComErro() {
        when(meetings.findByAudioPathIsNotNullAndAudioExpiresAtBefore(any())).thenThrow(new IllegalStateException("banco fora"));
        assertDoesNotThrow(service::scheduledPurge);
    }

    @Test
    void excluirContaApagaTodosOsAudiosInclusiveDeJobsComFalha() {
        Meeting a = meetingWithAudio(inDays(30));
        Meeting b = new Meeting(1L, "outra", "geral", "upload");
        b.attachAudio("b.mp3", 10, "audio/mpeg", inDays(5));
        Job falho = new Job(3L, "falho.wav");
        when(meetings.findByOwnerIdAndAudioPathIsNotNull(1L)).thenReturn(List.of(a, b));
        when(jobs.findWithAudioByOwner(1L)).thenReturn(List.of(falho));

        service.deleteAllOf(1L);

        verify(storage).delete("a.ogg");
        verify(storage).delete("b.mp3");
        verify(storage).delete("falho.wav");
        assertNull(falho.getAudioPath());
    }

    @Test
    void contentTypePorExtensao() {
        assertEquals("audio/ogg", AudioService.contentTypeOf("x.ogg"));
        assertEquals("audio/mpeg", AudioService.contentTypeOf("x.MP3"));
        assertEquals("audio/mp4", AudioService.contentTypeOf("x.m4a"));
        assertEquals("application/octet-stream", AudioService.contentTypeOf("x"));
    }

    private static <T> T any() {
        return org.mockito.ArgumentMatchers.any();
    }

    @Test
    void membroDeEquipeRecebe404NoAudioEnaoApaga() {
        Meeting m = meetingWithAudio(inDays(5));
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(10L, 2L)).thenReturn(Optional.of(m));
        assertThrows(NotFoundException.class, () -> service.open(2L, 10L));
        assertThrows(NotFoundException.class, () -> service.delete(2L, 10L));
        verify(storage, never()).delete(anyString());
        assertNotNull(m.getAudioPath());
    }

    // ---- plano ----

    @Test
    void planoGratisNaoOuveDeNovoMasPodeApagar() {
        when(plans.has(anyLong(), any())).thenReturn(false);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(meetingWithAudio(inDays(5))));

        var e = assertThrows(app.ouvira.api.exception.PaymentRequiredException.class, () -> service.open(1L, 10L));
        assertTrue(e.getMessage().contains("plano Pro"));
        verify(storage, never()).resolve(any());
        assertFalse(service.playbackAllowed(1L));

        service.delete(1L, 10L);   // apagar é sempre permitido
        verify(storage).delete("a.ogg");
    }

    @Test
    void rebaixarParaGratisEncurtaOPrazoAPartirDeAgoraEAvisa() {
        when(plans.planOf(1L)).thenReturn(app.ouvira.api.model.Plan.FREE);
        when(plans.audioRetentionDays(app.ouvira.api.model.Plan.FREE)).thenReturn(7);
        Meeting longo = meetingWithAudio(inDays(300));
        Meeting curto = meetingWithAudio(inDays(2));
        when(meetings.findByOwnerIdAndAudioPathIsNotNull(1L)).thenReturn(List.of(longo, curto));
        app.ouvira.api.model.AppUser user = new app.ouvira.api.model.AppUser("a@b.c");
        when(users.findById(1L)).thenReturn(Optional.of(user));

        service.applyPlanRetention(1L);

        assertEquals(inDays(7), longo.getAudioExpiresAt());
        assertEquals(inDays(2), curto.getAudioExpiresAt());   // quem já vencia antes não muda
        assertEquals(NOW, user.getAudioShortenedAt());
    }

    @Test
    void rebaixarSemNadaParaEncurtarNaoCriaAviso() {
        when(plans.planOf(1L)).thenReturn(app.ouvira.api.model.Plan.FREE);
        when(plans.audioRetentionDays(app.ouvira.api.model.Plan.FREE)).thenReturn(7);
        when(meetings.findByOwnerIdAndAudioPathIsNotNull(1L)).thenReturn(List.of(meetingWithAudio(inDays(3))));
        app.ouvira.api.model.AppUser user = new app.ouvira.api.model.AppUser("a@b.c");
        when(users.findById(1L)).thenReturn(Optional.of(user));

        service.applyPlanRetention(1L);

        assertNull(user.getAudioShortenedAt());
    }

    @Test
    void assinarUmPlanoPagoEstendeOPrazoELimpaOAviso() {
        when(plans.planOf(1L)).thenReturn(app.ouvira.api.model.Plan.PRO);
        when(plans.audioRetentionDays(app.ouvira.api.model.Plan.PRO)).thenReturn(365);
        Meeting m = meetingWithAudio(inDays(2));
        when(meetings.findByOwnerIdAndAudioPathIsNotNull(1L)).thenReturn(List.of(m));
        app.ouvira.api.model.AppUser user = new app.ouvira.api.model.AppUser("a@b.c");
        user.setAudioShortenedAt(NOW);
        when(users.findById(1L)).thenReturn(Optional.of(user));

        service.applyPlanRetention(1L);

        // sem data de criação conhecida (entidade nova), conta a partir de agora
        assertEquals(inDays(365), m.getAudioExpiresAt());
        assertNull(user.getAudioShortenedAt());
    }

    @Test
    void purgaApagaOsVencidosDoGratisEDosPagos() {
        Meeting vencido = meetingWithAudio(inDays(-1));
        when(meetings.findByAudioPathIsNotNullAndAudioExpiresAtBefore(any())).thenReturn(List.of(vencido));
        assertEquals(1, service.purgeExpired());
        verify(storage).delete("a.ogg");
        assertNull(vencido.getAudioPath());
    }
}
