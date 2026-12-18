package app.ouvira.api.controller;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.MeetingDetailResponse;
import app.ouvira.api.dto.MeetingSummaryResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.dto.SpeakerResponse;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.InvalidUploadException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.service.MeetingEventsService;
import app.ouvira.api.service.MeetingService;
import app.ouvira.api.service.TaskService;
import app.ouvira.api.service.UploadService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@WebMvcTest(MeetingController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
class MeetingControllerTest {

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
    @MockitoBean UploadService uploads;
    @MockitoBean MeetingService meetings;
    @MockitoBean TaskService tasks;
    @MockitoBean MeetingEventsService events;
    @MockitoBean app.ouvira.api.service.AudioService audio;
    @MockitoBean app.ouvira.api.service.SummaryRetryService summaryRetry;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    private static MockMultipartFile audio() {
        return new MockMultipartFile("file", "reuniao.mp3", "audio/mpeg", new byte[] {1, 2, 3});
    }

    @Test
    void semLoginRetorna401ou403() throws Exception {
        mvc.perform(get("/api/meetings")).andExpect(status().is4xxClientError());
    }

    @Test
    void uploadCriado201() throws Exception {
        when(uploads.upload(eq(1L), any(), eq("Daily"), eq("daily"), eq("upload"), isNull()))
                .thenReturn(new QueueResponse(new java.util.UUID(0, 7L), "QUEUED", 1, "em alguns minutos"));
        mvc.perform(multipart("/api/meetings").file(audio()).param("title", "Daily").param("type", "daily")
                        .param("source", "upload").with(ana()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("00000000-0000-0000-0000-000000000007"))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.queuePosition").value(1))
                .andExpect(jsonPath("$.etaText").value("em alguns minutos"));
    }

    @Test
    void uploadGuardaQuemFalouQueAExtensaoMandou() throws Exception {
        String limpo = "[{\"name\":\"Ana Souza\",\"startMs\":0,\"endMs\":4000}]";
        when(uploads.upload(eq(1L), any(), any(), any(), any(), eq(limpo)))
                .thenReturn(new QueueResponse(new java.util.UUID(0, 7L), "QUEUED", 1, "em alguns minutos"));
        mvc.perform(multipart("/api/meetings").file(audio())
                        .param("speakers", "{\"turns\":[{\"name\":\"  Ana   Souza \",\"startMs\":0,\"endMs\":4000},{\"name\":\"\",\"startMs\":1,\"endMs\":2}]}")
                        .with(ana()))
                .andExpect(status().isCreated());
    }

    @Test
    void uploadSemArquivoRetorna400() throws Exception {
        mvc.perform(multipart("/api/meetings").param("title", "x").with(ana()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void uploadInvalidoRetorna400EmPortugues() throws Exception {
        when(uploads.upload(eq(1L), any(), any(), any(), any(), any()))
                .thenThrow(new InvalidUploadException("Formato não suportado."));
        mvc.perform(multipart("/api/meetings").file(audio()).with(ana()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Formato não suportado."));
    }

    @Test
    void uploadAcimaDaCotaRetorna403() throws Exception {
        when(uploads.upload(eq(1L), any(), any(), any(), any(), any())).thenThrow(new QuotaExceededException(600));
        mvc.perform(multipart("/api/meetings").file(audio()).with(ana()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Você atingiu o limite de 600 minutos de áudio neste mês."));
    }

    @Test
    void listaComFiltros() throws Exception {
        when(meetings.page(1L, "daily", "DONE", null, null)).thenReturn(new app.ouvira.api.dto.MeetingPage(List.of(new MeetingSummaryResponse(
                new java.util.UUID(0, 3L), "Daily", "daily", 90, OffsetDateTime.parse("2026-01-01T10:00:00Z"), "DONE",
                List.of(new SpeakerResponse("SPEAKER_00", "Falante 1", "#0F766E")), "bot_meet", null)), null));
        mvc.perform(get("/api/meetings").param("q", "daily").param("status", "DONE").with(ana()))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Next-Cursor"))
                .andExpect(jsonPath("$[0].source").value("bot_meet"))
                .andExpect(jsonPath("$[0].durationSec").value(90))
                .andExpect(jsonPath("$[0].speakers[0].color").value("#0F766E"));
    }

    @Test
    void paginaComMaisReunioesMandaOCursorNoCabecalho() throws Exception {
        var cursor = new java.util.UUID(0, 9L);
        when(meetings.page(1L, null, null, 20, "x")).thenReturn(new app.ouvira.api.dto.MeetingPage(List.of(), cursor));
        mvc.perform(get("/api/meetings").param("limit", "20").param("before", "x").with(ana()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Next-Cursor", cursor.toString()));
    }

    @Test
    void limiteInvalidoDa400EmPortugues() throws Exception {
        when(meetings.page(1L, null, null, 500, null))
                .thenThrow(new app.ouvira.api.exception.BadRequestException("O limite precisa estar entre 1 e 100."));
        mvc.perform(get("/api/meetings").param("limit", "500").with(ana()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O limite precisa estar entre 1 e 100."));
    }

    @Test
    void detalheSegueOContrato() throws Exception {
        when(meetings.get(1L, 3L)).thenReturn(new MeetingDetailResponse(new java.util.UUID(0, 3L), "Daily", "daily", "DONE", 90,
                OffsetDateTime.parse("2026-01-01T10:00:00Z"), List.of(), List.of(), "Resumo", List.of("Decisão"),
                List.of(new TaskResponse(new java.util.UUID(0, 1L), new java.util.UUID(0, 3L), "Daily", "Fazer X", "Ana", null, false, 12))));
        mvc.perform(get("/api/meetings/" + u(3)).with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value("Resumo"))
                .andExpect(jsonPath("$.decisions[0]").value("Decisão"))
                .andExpect(jsonPath("$.tasks[0].startSec").value(12))
                .andExpect(jsonPath("$.tasks[0].text").value("Fazer X"));
    }

    @Test
    void detalheDeReuniaoQueFalhouTrazErrorCode() throws Exception {
        when(meetings.get(1L, 4L)).thenReturn(new MeetingDetailResponse(new java.util.UUID(0, 4L), "Daily", "daily", "FAILED", null,
                OffsetDateTime.parse("2026-01-01T10:00:00Z"), List.of(), List.of(), null, List.of(), List.of(),
                null, null, MeetingErrorCode.TRANSCRIPTION_FAILED));
        mvc.perform(get("/api/meetings/" + u(4)).with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorCode").value("TRANSCRIPTION_FAILED"));
    }

    @Test
    void detalheSemFalhaTemErrorCodeNulo() throws Exception {
        when(meetings.get(1L, 3L)).thenReturn(new MeetingDetailResponse(new java.util.UUID(0, 3L), "Daily", "daily", "DONE", 90,
                OffsetDateTime.parse("2026-01-01T10:00:00Z"), List.of(), List.of(), "Resumo", List.of(), List.of()));
        mvc.perform(get("/api/meetings/" + u(3)).with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errorCode").isEmpty());
    }

    @Test
    void idInvalidoOuDesconhecidoRetorna404() throws Exception {
        // #161: id que não é UUID (nem número da transição) é tratado como reunião inexistente
        mvc.perform(get("/api/meetings/abc").with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("erro"))
                .andExpect(jsonPath("$.message").value("Reunião não encontrada."));
        mvc.perform(patch("/api/meetings/abc").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/meetings/abc").with(ana())).andExpect(status().isNotFound());
        mvc.perform(post("/api/meetings/abc/reprocess").with(ana())).andExpect(status().isNotFound());
        mvc.perform(post("/api/meetings/abc/tasks").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"x\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/meetings/abc/events").with(ana())).andExpect(status().isNotFound());
        // UUID que não existe e número grande demais também
        mvc.perform(get("/api/meetings/3f2b8c1e-0000-4000-8000-000000000000").with(ana()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/meetings/99999999999999999999").with(ana())).andExpect(status().isNotFound());
    }

    @Test
    void idPublicoUuidChegaAoServicoComOIdInterno() throws Exception {
        java.util.UUID publico = java.util.UUID.fromString("3f2b8c1e-1111-4000-8000-000000000003");
        when(meetingRepository.findIdByPublicId(publico)).thenReturn(java.util.Optional.of(3L));
        when(meetings.get(1L, 3L)).thenReturn(new MeetingDetailResponse(publico, "Daily", "daily", "DONE", 90,
                OffsetDateTime.parse("2026-01-01T10:00:00Z"), List.of(), List.of(), "Resumo", List.of(),
                List.of()));
        mvc.perform(get("/api/meetings/" + publico).with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(publico.toString()));
    }

    @Test
    void metodoNaoSuportadoNaoViraErro500() throws Exception {
        mvc.perform(put("/api/meetings/" + u(3)).with(ana()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value("erro"));
    }

    @Test
    void reuniaoDeOutraPessoaRetorna404() throws Exception {
        when(meetings.get(1L, 99L)).thenThrow(new NotFoundException("Reunião não encontrada."));
        mvc.perform(get("/api/meetings/" + u(99)).with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Reunião não encontrada."));
    }

    @Test
    void patchAtualizaReuniao() throws Exception {
        when(meetings.update(eq(1L), eq(3L), any())).thenReturn(new MeetingDetailResponse(new java.util.UUID(0, 3L), "Novo", "geral",
                "DONE", 90, OffsetDateTime.parse("2026-01-01T10:00:00Z"), List.of(), List.of(), null, List.of(), List.of()));
        mvc.perform(patch("/api/meetings/" + u(3)).with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Novo\",\"speakers\":[{\"label\":\"SPEAKER_00\",\"name\":\"Ana\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Novo"));
    }

    @Test
    void tituloLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(patch("/api/meetings/" + u(3)).with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "t".repeat(201) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O título pode ter até 200 caracteres."));
    }

    @Test
    void deleteRetorna204() throws Exception {
        mvc.perform(delete("/api/meetings/" + u(3)).with(ana())).andExpect(status().isNoContent());
    }

    @Test
    void reprocessRetorna202() throws Exception {
        when(meetings.reprocess(1L, 3L)).thenReturn(new QueueResponse(new java.util.UUID(0, 3L), "QUEUED", 2, "em alguns minutos"));
        mvc.perform(post("/api/meetings/" + u(3) + "/reprocess").with(ana()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.queuePosition").value(2));
    }

    @Test
    void reprocessForaDeFailedRetorna409() throws Exception {
        when(meetings.reprocess(1L, 3L)).thenThrow(new ConflictException("Só dá para reprocessar reuniões que falharam."));
        mvc.perform(post("/api/meetings/" + u(3) + "/reprocess").with(ana())).andExpect(status().isConflict());
    }

    @Test
    void eventosAbremSse() throws Exception {
        when(events.subscribe(1L, 3L)).thenReturn(new SseEmitter());
        mvc.perform(get("/api/meetings/" + u(3) + "/events").with(ana()).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted());
    }

    @Test
    void criaTarefa() throws Exception {
        when(tasks.create(eq(1L), eq(3L), any())).thenReturn(
                new TaskResponse(new java.util.UUID(0, 5L), new java.util.UUID(0, 3L), "Daily", "Enviar ata", "Ana", null, false, null));
        mvc.perform(post("/api/meetings/" + u(3) + "/tasks").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Enviar ata\",\"owner\":\"Ana\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("00000000-0000-0000-0000-000000000005"));
    }

    @Test
    void tarefaSemTextoRetorna400() throws Exception {
        mvc.perform(post("/api/meetings/" + u(3) + "/tasks").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escreva a tarefa."));
    }

    @org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp;

    private java.nio.file.Path oggFile() throws Exception {
        return java.nio.file.Files.write(tmp.resolve("a.ogg"), "0123456789".getBytes());
    }

    @Test
    void audioServeComContentTypeCorreto() throws Exception {
        when(audio.open(1L, 10L)).thenReturn(new app.ouvira.api.service.AudioService.AudioFile(oggFile(), "audio/ogg", 10));
        mvc.perform(get("/api/meetings/" + u(10) + "/audio").with(ana()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("audio/ogg"))
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(content().bytes("0123456789".getBytes()));
    }

    @Test
    void audioNoPlanoGratisDa402ComCodigoEMensagemEmPortugues() throws Exception {
        when(audio.open(1L, 10L)).thenThrow(new app.ouvira.api.exception.PaymentRequiredException(
                "Ouvir de novo é do plano Pro. Faça o upgrade para ouvir o áudio guardado."));
        mvc.perform(get("/api/meetings/" + u(10) + "/audio").with(ana()))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("PLAN_REQUIRED"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("plano Pro")));
    }

    @Test
    void audioComRangeRetorna206ComOTrecho() throws Exception {
        when(audio.open(1L, 10L)).thenReturn(new app.ouvira.api.service.AudioService.AudioFile(oggFile(), "audio/ogg", 10));
        mvc.perform(get("/api/meetings/" + u(10) + "/audio").header("Range", "bytes=2-5").with(ana()))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 2-5/10"))
                .andExpect(content().bytes("2345".getBytes()));
    }

    @Test
    void audioDeOutraPessoaRetorna404() throws Exception {
        when(audio.open(1L, 99L)).thenThrow(new NotFoundException("Reunião não encontrada."));
        mvc.perform(get("/api/meetings/" + u(99) + "/audio").with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void audioSemLoginNaoServe() throws Exception {
        mvc.perform(get("/api/meetings/" + u(10) + "/audio")).andExpect(status().is4xxClientError());
    }

    @Test
    void deleteAudioRetorna204() throws Exception {
        mvc.perform(delete("/api/meetings/" + u(10) + "/audio").with(ana())).andExpect(status().isNoContent());
        org.mockito.Mockito.verify(audio).delete(1L, 10L);
    }

    @Test
    void deleteAudioDeOutraPessoaRetorna404() throws Exception {
        org.mockito.Mockito.doThrow(new NotFoundException("Reunião não encontrada.")).when(audio).delete(1L, 99L);
        mvc.perform(delete("/api/meetings/" + u(99) + "/audio").with(ana())).andExpect(status().isNotFound());
    }

    @Test
    void detalheExpoeAudioDisponivelEPrazo() throws Exception {
        OffsetDateTime expira = OffsetDateTime.parse("2027-12-04T12:00:00Z");
        when(meetings.get(1L, 10L)).thenReturn(new MeetingDetailResponse(new java.util.UUID(0, 10L), "Daily", "daily", "DONE", 90,
                OffsetDateTime.parse("2026-12-04T12:00:00Z"), List.of(), List.of(), "r", List.of(), List.of(),
                null, null, null, true, expira));
        mvc.perform(get("/api/meetings/" + u(10)).with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audioAvailable").value(true))
                .andExpect(jsonPath("$.audioExpiresAt").exists());
    }
}
