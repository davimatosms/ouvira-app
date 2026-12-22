package app.ouvira.api.controller;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.LiveMeetingResponse;
import app.ouvira.api.dto.LiveSegmentEvent;
import app.ouvira.api.dto.LiveViewResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.PaymentRequiredException;
import app.ouvira.api.service.LiveMeetingService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(LiveMeetingController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
@TestPropertySource(properties = "ouvira.live.chunk-rate-limit-per-minute=3")
class LiveMeetingControllerTest {

    /** Converte o id público (#161) no id interno. */
    @MockitoBean app.ouvira.api.repository.MeetingRepository meetingRepository;
    @MockitoBean app.ouvira.api.repository.TeamRepository teamRepository;
    @MockitoBean app.ouvira.api.repository.TeamInviteRepository teamInviteRepository;
    @MockitoBean app.ouvira.api.repository.AppUserRepository appUserRepository;
    @MockitoBean app.ouvira.api.repository.TaskRepository taskRepository;
    @MockitoBean app.ouvira.api.repository.BotSessionRepository botSessionRepository;
    @MockitoBean app.ouvira.api.repository.WebhookEndpointRepository webhookEndpointRepository;
    @MockitoBean app.ouvira.api.repository.WebhookDeliveryRepository webhookDeliveryRepository;
    @MockitoBean app.ouvira.api.repository.McpTokenRepository mcpTokenRepository;
    @MockitoBean app.ouvira.api.repository.CalendarEventRepository calendarEventRepository;

    @org.junit.jupiter.api.BeforeEach
    void idsPublicos() {
        app.ouvira.api.support.IdsDeTeste.traduz(meetingRepository, r -> r::findIdByPublicId);
        app.ouvira.api.support.IdsDeTeste.traduz(taskRepository, r -> r::findIdByPublicId);
        app.ouvira.api.support.IdsDeTeste.traduz(teamRepository, r -> r::findIdByPublicId);
    }

    @Autowired MockMvc mvc;
    @MockitoBean LiveMeetingService live;

    private static RequestPostProcessor usuario(long id) {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(id, "u" + id + "@x.com"), null, List.of()));
    }

    private static MockMultipartFile trecho() {
        return new MockMultipartFile("file", "t.webm", "audio/webm", new byte[] {1, 2, 3});
    }

    @Test
    void semLoginNaoEntra() throws Exception {
        mvc.perform(post("/api/meetings/live")).andExpect(status().is4xxClientError());
    }

    @Test
    void startCriado201() throws Exception {
        when(live.start(1L, "Daily", null)).thenReturn(new LiveMeetingResponse(new java.util.UUID(0, 9L), "LIVE", 0));
        mvc.perform(post("/api/meetings/live").with(usuario(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Daily\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("00000000-0000-0000-0000-000000000009"))
                .andExpect(jsonPath("$.status").value("LIVE"))
                .andExpect(jsonPath("$.nextSeq").value(0));
    }

    @Test
    void startComTipoPassaOTipo() throws Exception {
        when(live.start(1L, "Venda", "cliente")).thenReturn(new LiveMeetingResponse(new java.util.UUID(0, 9L), "LIVE", 0));
        mvc.perform(post("/api/meetings/live").with(usuario(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Venda\",\"type\":\"cliente\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void startComTipoInvalidoDa400EmPortugues() throws Exception {
        when(live.start(1L, null, "festa")).thenThrow(new app.ouvira.api.exception.InvalidUploadException("Tipo de reunião inválido."));
        mvc.perform(post("/api/meetings/live").with(usuario(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"festa\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tipo de reunião inválido."));
    }

    @Test
    void tituloLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/meetings/live").with(usuario(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "t".repeat(201) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O título pode ter até 200 caracteres."));
    }

    @Test
    void startSemPlanoDa402ComCodigo() throws Exception {
        when(live.start(eq(1L), any(), any())).thenThrow(new PaymentRequiredException("Notas ao vivo são dos planos pagos."));
        mvc.perform(post("/api/meetings/live").with(usuario(1)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("PLAN_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Notas ao vivo são dos planos pagos."));
    }

    @Test
    void trechoAceito202() throws Exception {
        when(live.chunk(eq(2L), eq(9L), any(), eq(0), eq(0L))).thenReturn(new LiveMeetingResponse(new java.util.UUID(0, 9L), "LIVE", 1));
        mvc.perform(multipart("/api/meetings/" + u(9) + "/live/chunks").file(trecho()).param("seq", "0").param("startMs", "0").with(usuario(2)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.nextSeq").value(1));
    }

    @Test
    void trechoForaDeOrdemDa409ENaoEncontradaDa404() throws Exception {
        when(live.chunk(eq(3L), eq(9L), any(), eq(5), eq(0L))).thenThrow(new ConflictException("Trecho fora de ordem: a API espera o trecho 1."));
        when(live.chunk(eq(3L), eq(8L), any(), eq(0), eq(0L))).thenThrow(new NotFoundException("Reunião não encontrada."));
        mvc.perform(multipart("/api/meetings/" + u(9) + "/live/chunks").file(trecho()).param("seq", "5").with(usuario(3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Trecho fora de ordem: a API espera o trecho 1."));
        mvc.perform(multipart("/api/meetings/" + u(8) + "/live/chunks").file(trecho()).param("seq", "0").with(usuario(3)))
                .andExpect(status().isNotFound());
    }

    @Test
    void trechosPassandoDoLimiteDa429PorUsuario() throws Exception {
        when(live.chunk(any(Long.class), any(Long.class), any(), any(Integer.class), any(Long.class)))
                .thenReturn(new LiveMeetingResponse(new java.util.UUID(0, 9L), "LIVE", 1));
        for (int i = 0; i < 3; i++) {
            mvc.perform(multipart("/api/meetings/" + u(9) + "/live/chunks").file(trecho()).param("seq", "0").with(usuario(4)))
                    .andExpect(status().isAccepted());
        }
        mvc.perform(multipart("/api/meetings/" + u(9) + "/live/chunks").file(trecho()).param("seq", "0").with(usuario(4)))
                .andExpect(status().isTooManyRequests());
        mvc.perform(multipart("/api/meetings/" + u(9) + "/live/chunks").file(trecho()).param("seq", "0").with(usuario(5)))
                .andExpect(status().isAccepted());
    }

    @Test
    void stopEnfileira201() throws Exception {
        when(live.stop(1L, 9L, null)).thenReturn(new QueueResponse(new java.util.UUID(0, 9L), "QUEUED", 1, "em alguns minutos"));
        mvc.perform(post("/api/meetings/" + u(9) + "/live/stop").with(usuario(1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("QUEUED"));
    }

    @Test
    void stopGuardaQuemFalouQueAExtensaoMandou() throws Exception {
        when(live.stop(1L, 9L, "[{\"name\":\"Ana\",\"startMs\":10,\"endMs\":20}]"))
                .thenReturn(new QueueResponse(new java.util.UUID(0, 9L), "QUEUED", 1, "em alguns minutos"));
        mvc.perform(post("/api/meetings/" + u(9) + "/live/stop").with(usuario(1))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"turns\":[{\"name\":\"Ana\",\"startMs\":10,\"endMs\":20}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("QUEUED"));
    }

    @Test
    void verAoVivoDevolveTrechosENotas() throws Exception {
        when(live.view(1L, 9L)).thenReturn(new LiveViewResponse(new java.util.UUID(0, 9L), "LIVE", 3, 30_000, "- tópico", null,
                List.of(new LiveSegmentEvent(4, 0, 12_000, "um")), false));
        when(live.view(1L, 8L)).thenThrow(new NotFoundException("Reunião não encontrada."));
        when(live.view(1L, 7L)).thenThrow(new ConflictException("Esta reunião não está ao vivo."));
        mvc.perform(get("/api/meetings/" + u(9) + "/live").with(usuario(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextSeq").value(3))
                .andExpect(jsonPath("$.notesMd").value("- tópico"))
                .andExpect(jsonPath("$.segments[0].text").value("um"));
        mvc.perform(get("/api/meetings/" + u(8) + "/live").with(usuario(1))).andExpect(status().isNotFound());
        mvc.perform(get("/api/meetings/" + u(7) + "/live").with(usuario(1))).andExpect(status().isConflict());
    }

    @Test
    void pingNaPausaDa200EReuniaoEncerradaDa409() throws Exception {
        when(live.ping(1L, 9L)).thenReturn(new LiveMeetingResponse(new java.util.UUID(0, 9L), "LIVE", 4));
        when(live.ping(1L, 7L)).thenThrow(new ConflictException("Esta reunião não está ao vivo."));
        mvc.perform(post("/api/meetings/" + u(9) + "/live/ping").with(usuario(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextSeq").value(4));
        mvc.perform(post("/api/meetings/" + u(7) + "/live/ping").with(usuario(1))).andExpect(status().isConflict());
    }

    @Test
    void descartarDa204E409QuandoNaoEstaAoVivo() throws Exception {
        doThrow(new ConflictException("Esta reunião não está ao vivo.")).when(live).discard(1L, 7L);
        mvc.perform(delete("/api/meetings/" + u(9) + "/live").with(usuario(1))).andExpect(status().isNoContent());
        verify(live).discard(1L, 9L);
        mvc.perform(delete("/api/meetings/" + u(7) + "/live").with(usuario(1))).andExpect(status().isConflict());
    }
}
