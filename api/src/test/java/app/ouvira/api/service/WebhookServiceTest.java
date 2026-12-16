package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.WebhookRequest;
import app.ouvira.api.dto.WebhookResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.dto.WebhookDeliveryResponse;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Task;
import app.ouvira.api.model.WebhookDelivery;
import app.ouvira.api.model.WebhookEndpoint;
import app.ouvira.api.provider.UrlGuard;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import app.ouvira.api.repository.WebhookDeliveryRepository;
import app.ouvira.api.repository.WebhookEndpointRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetAddress;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class WebhookServiceTest {

    WebhookEndpointRepository endpoints = mock(WebhookEndpointRepository.class);
    WebhookDeliveryRepository deliveries = mock(WebhookDeliveryRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    TokenCipher cipher = new TokenCipher(Base64.getEncoder().encodeToString(new byte[32]));
    UrlGuard.Resolver publicDns = host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34})};
    WebhookService service;

    @BeforeEach
    void setUp() {
        service = build(publicDns, cipher);
        when(endpoints.save(any(WebhookEndpoint.class))).thenAnswer(i -> i.getArgument(0));
        when(deliveries.save(any(WebhookDelivery.class))).thenAnswer(i -> i.getArgument(0));
    }

    private WebhookService build(UrlGuard.Resolver dns, TokenCipher c) {
        return new WebhookService(endpoints, deliveries, meetings, summaries, tasks, c, dns, new ObjectMapper(), "https://app.ouvira.test/");
    }

    @Test
    void criaComSegredoMostradoUmaVezECifradoNoBanco() {
        WebhookResponse r = service.create(1L, new WebhookRequest("https://hooks.example/in", List.of("meeting.ready", "tasks.created", "meeting.ready")));

        assertTrue(r.secret().startsWith("whsec_"));
        assertEquals(List.of("meeting.ready", "tasks.created"), r.events());
        ArgumentCaptor<WebhookEndpoint> saved = ArgumentCaptor.forClass(WebhookEndpoint.class);
        verify(endpoints).save(saved.capture());
        assertNotEquals(r.secret(), saved.getValue().getSecretEnc());
        assertFalse(saved.getValue().getSecretEnc().contains(r.secret()));
    }

    @Test
    void recusaUrlHttpSemUsuarioEEventoDesconhecido() {
        assertEquals("A URL precisa começar com https://.",
                assertThrows(BadRequestException.class, () -> service.create(1L, new WebhookRequest("http://hooks.example", List.of("meeting.ready")))).getMessage());
        assertThrows(BadRequestException.class, () -> service.create(1L, new WebhookRequest("https://hooks.example", List.of("meeting.deleted"))));
        verify(endpoints, never()).save(any());
    }

    @Test
    void recusaUrlQueApontaParaRedeInternaJaNoCadastro() {
        UrlGuard.Resolver internal = host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{10, 0, 0, 7})};
        WebhookService s = build(internal, cipher);
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> s.create(1L, new WebhookRequest("https://intranet.example/hook", List.of("meeting.ready"))));
        assertEquals("Essa URL aponta para uma rede interna e não é aceita.", e.getMessage());
        WebhookService real = build(UrlGuard.SYSTEM, cipher); // IP literal não precisa de rede
        assertThrows(BadRequestException.class,
                () -> real.create(1L, new WebhookRequest("https://169.254.169.254/x", List.of("meeting.ready"))));
        assertThrows(BadRequestException.class,
                () -> real.create(1L, new WebhookRequest("https://localhost/x", List.of("meeting.ready"))));
    }

    @Test
    void limitaOTotalDeWebhooksPorPessoa() {
        when(endpoints.countByOwnerId(1L)).thenReturn((long) WebhookService.MAX_ENDPOINTS);
        assertThrows(BadRequestException.class, () -> service.create(1L, new WebhookRequest("https://hooks.example", List.of("meeting.ready"))));
    }

    @Test
    void semChaveDeCifraDaIndisponivel() {
        WebhookService s = build(publicDns, new TokenCipher(""));
        assertThrows(IntegrationUnavailableException.class, () -> s.create(1L, new WebhookRequest("https://hooks.example", List.of("meeting.ready"))));
    }

    @Test
    void webhookDeOutraPessoaDa404() {
        when(endpoints.findByIdAndOwnerId(5L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.delete(2L, 5L));
        assertThrows(NotFoundException.class, () -> service.test(2L, 5L));
        assertThrows(NotFoundException.class, () -> service.deliveries(2L, 5L));
    }

    @Test
    void reuniaoProntaEnfileiraSoParaQuemAssinouEGeraTasksCreated() {
        Meeting m = spy(new Meeting(1L, "Planejamento", "geral", "upload"));
        doReturn(10L).when(m).getId();
        when(meetings.findById(10L)).thenReturn(Optional.of(m));
        WebhookEndpoint all = spy(new WebhookEndpoint(1L, "https://a.example", "x", List.of("meeting.ready", "tasks.created")));
        WebhookEndpoint onlyFailed = spy(new WebhookEndpoint(1L, "https://b.example", "x", List.of("meeting.failed")));
        doReturn(1L).when(all).getId();
        doReturn(2L).when(onlyFailed).getId();
        when(endpoints.findByOwnerIdAndActiveTrue(1L)).thenReturn(List.of(all, onlyFailed));
        when(tasks.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(new Task(10L, "Ana", "Enviar ata", null, null)));

        service.meetingReady(1L, 10L);

        ArgumentCaptor<WebhookDelivery> saved = ArgumentCaptor.forClass(WebhookDelivery.class);
        verify(deliveries, times(2)).save(saved.capture());
        assertEquals(List.of("meeting.ready", "tasks.created"), saved.getAllValues().stream().map(WebhookDelivery::getEvent).toList());
        assertTrue(saved.getAllValues().stream().allMatch(d -> d.getEndpointId() == 1L));
        String payload = saved.getAllValues().get(0).getPayloadJson();
        assertTrue(payload.contains("\"event\":\"meeting.ready\""));
        assertTrue(payload.contains("https://app.ouvira.test/app/reuniao/?id=" + m.getPublicId()));
        assertTrue(payload.contains("\"id\":\"" + m.getPublicId() + "\""));
        assertFalse(payload.contains("\"id\":10"));   // a chave interna não sai no evento (#235)
        assertTrue(payload.contains("Enviar ata"));
        assertFalse(payload.contains("audio"));
    }

    @Test
    void falhaDeReuniaoEnfileiraMeetingFailed() {
        Meeting m = spy(new Meeting(1L, "Daily", "daily", "upload"));
        doReturn(10L).when(m).getId();
        when(meetings.findById(10L)).thenReturn(Optional.of(m));
        WebhookEndpoint e = spy(new WebhookEndpoint(1L, "https://a.example", "x", List.of("meeting.failed")));
        doReturn(1L).when(e).getId();
        when(endpoints.findByOwnerIdAndActiveTrue(1L)).thenReturn(List.of(e));

        service.meetingFailed(1L, 10L, "TRANSCRIPTION_FAILED");

        ArgumentCaptor<WebhookDelivery> saved = ArgumentCaptor.forClass(WebhookDelivery.class);
        verify(deliveries).save(saved.capture());
        assertEquals("meeting.failed", saved.getValue().getEvent());
        assertTrue(saved.getValue().getPayloadJson().contains("TRANSCRIPTION_FAILED"));
    }

    @Test
    void publicarNuncaLancaMesmoComErroNoBanco() {
        when(meetings.findById(anyLong())).thenThrow(new RuntimeException("db fora"));
        assertDoesNotThrow(() -> service.meetingReady(1L, 10L));
        assertDoesNotThrow(() -> service.meetingFailed(1L, 10L, "INTERNAL"));
    }

    private static long anyLong() {
        return org.mockito.ArgumentMatchers.anyLong();
    }

    private WebhookEndpoint endpoint(long id) {
        WebhookEndpoint e = new WebhookEndpoint(1L, "https://hooks.example/in", "x", List.of("meeting.ready"));
        ReflectionTestUtils.setField(e, "id", id);
        when(endpoints.findByIdAndOwnerId(id, 1L)).thenReturn(Optional.of(e));
        return e;
    }

    private WebhookDelivery entrega(long id, long endpointId, String status) {
        WebhookDelivery d = new WebhookDelivery(endpointId, "meeting.ready", "{\"id\":\"evt_1\",\"event\":\"meeting.ready\"}");
        ReflectionTestUtils.setField(d, "id", id);
        d.setStatus(status);
        d.setAttempts(5);
        when(deliveries.findById(id)).thenReturn(Optional.of(d));
        return d;
    }

    @Test
    void reenviarCopiaEventoECorpoNumaEntregaNovaENaoMexeNaAntiga() {
        endpoint(5L);
        WebhookDelivery antiga = entrega(9L, 5L, WebhookDelivery.FAILED);

        WebhookDeliveryResponse r = service.retry(1L, 5L, 9L);

        ArgumentCaptor<WebhookDelivery> nova = ArgumentCaptor.forClass(WebhookDelivery.class);
        verify(deliveries).save(nova.capture());
        assertNotSame(antiga, nova.getValue());
        assertEquals(5L, nova.getValue().getEndpointId());
        assertEquals("meeting.ready", nova.getValue().getEvent());
        assertEquals(antiga.getPayloadJson(), nova.getValue().getPayloadJson());
        assertEquals(WebhookDelivery.PENDING, nova.getValue().getStatus());
        assertEquals(0, nova.getValue().getAttempts());
        assertEquals(WebhookDelivery.PENDING, r.status());
        assertEquals(WebhookDelivery.FAILED, antiga.getStatus());
        assertEquals(5, antiga.getAttempts());
    }

    @Test
    void reenviarRecusaEntregaDeOutroEndpointInativoOuQueNaoFalhou() {
        endpoint(5L);
        entrega(9L, 6L, WebhookDelivery.FAILED);                 // de outro endpoint
        assertThrows(NotFoundException.class, () -> service.retry(1L, 5L, 9L));
        assertThrows(NotFoundException.class, () -> service.retry(1L, 5L, 99L));
        when(endpoints.findByIdAndOwnerId(5L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.retry(2L, 5L, 9L));

        entrega(10L, 5L, WebhookDelivery.SUCCESS);
        assertEquals("Só dá para reenviar uma entrega que falhou.",
                assertThrows(ConflictException.class, () -> service.retry(1L, 5L, 10L)).getMessage());

        endpoint(5L).disable("muitas falhas");
        entrega(11L, 5L, WebhookDelivery.FAILED);
        assertThrows(ConflictException.class, () -> service.retry(1L, 5L, 11L));
        verify(deliveries, never()).save(any());
    }
}
