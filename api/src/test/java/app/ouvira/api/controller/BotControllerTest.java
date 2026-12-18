package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.BotInternalDtos;
import app.ouvira.api.dto.BotSessionResponse;
import app.ouvira.api.dto.BotSettingsRequest;
import app.ouvira.api.dto.BotSettingsResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.IntegrationExceptionHandler;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.service.BotService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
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

@WebMvcTest({BotController.class, BotInternalController.class})
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, IntegrationExceptionHandler.class, SecurityConfig.class})
@TestPropertySource(properties = "ouvira.bot.api-token=segredo-do-robo")
class BotControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean BotService bots;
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

    static final java.util.UUID SESSAO = java.util.UUID.fromString("00000000-0000-4000-8000-000000000009");

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    private static BotSessionResponse session(String status) {
        return new BotSessionResponse(SESSAO, "MEET", "Google Meet", "Daily", OffsetDateTime.parse("2026-12-08T10:00:00Z"), status, null,
                null, true, false, null, null, List.of());
    }

    @Test
    void rotasDoUsuarioExigemLogin() throws Exception {
        mvc.perform(get("/api/bot/settings")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/bot/join").contentType(MediaType.APPLICATION_JSON).content("{\"meetingUrl\":\"x\"}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/bot/sessions/9")).andExpect(status().isUnauthorized());
    }

    @Test
    void configuracoesLeemEGravamARegra() throws Exception {
        when(bots.settings(1L)).thenReturn(new BotSettingsResponse("TODAS", "Ouvira Notetaker", 2, "robo@exemplo.com"));
        mvc.perform(get("/api/bot/settings").with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rule").value("TODAS")).andExpect(jsonPath("$.maxConcurrent").value(2))
                .andExpect(jsonPath("$.inviteEmail").value("robo@exemplo.com"));
        when(bots.updateSettings(1L, new BotSettingsRequest("EXTERNOS", null))).thenReturn(new BotSettingsResponse("EXTERNOS", "Ouvira Notetaker", 2, null));
        mvc.perform(put("/api/bot/settings").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"rule\":\"EXTERNOS\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rule").value("EXTERNOS"));
    }

    @Test
    void enviarRoboAgoraValidaOLink() throws Exception {
        when(bots.join(1L, "https://meet.google.com/abc-defg-hij", null)).thenReturn(session("AGENDADO"));
        mvc.perform(post("/api/bot/join").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"meetingUrl\":\"https://meet.google.com/abc-defg-hij\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("AGENDADO"));
        mvc.perform(post("/api/bot/join").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        when(bots.join(1L, "https://zoom.us/j/123456789", null)).thenThrow(new BadRequestException("O robô do Ouvira ainda não entra em reuniões do Zoom."));
        mvc.perform(post("/api/bot/join").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"meetingUrl\":\"https://zoom.us/j/123456789\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("O robô do Ouvira ainda não entra em reuniões do Zoom."));
    }

    @Test
    void enviarRoboAgoraAceitaEmailsDosParticipantes() throws Exception {
        when(bots.join(1L, "https://meet.google.com/abc-defg-hij", java.util.List.of("ana@cliente.com"))).thenReturn(session("AGENDADO"));
        mvc.perform(post("/api/bot/join").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"meetingUrl\":\"https://meet.google.com/abc-defg-hij\",\"participantEmails\":[\"ana@cliente.com\"]}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/bot/join").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"meetingUrl\":\"https://meet.google.com/abc-defg-hij\",\"participantEmails\":[\"nao-e-email\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Um dos e-mails de participantes não é válido."));
    }

    @Test
    void linkLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/bot/join").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"meetingUrl\":\"" + "u".repeat(2001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O link da reunião pode ter até 2000 caracteres."));
    }

    @Test
    void statusDaSessaoETirarORobo() throws Exception {
        when(botSessionRepository.findIdByPublicId(SESSAO)).thenReturn(java.util.Optional.of(9L));
        when(bots.get(1L, 9L)).thenReturn(session("GRAVANDO"));
        mvc.perform(get("/api/bot/sessions/" + SESSAO).with(ana())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRAVANDO")).andExpect(jsonPath("$.id").value(SESSAO.toString()));
        when(bots.cancel(1L, 9L)).thenReturn(session("CANCELADO"));
        mvc.perform(delete("/api/bot/sessions/" + SESSAO).with(ana())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    @Test
    void sessaoPeloNumeroOuDeOutraPessoaDa404() throws Exception {
        mvc.perform(get("/api/bot/sessions/9").with(ana())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/bot/sessions/9").with(ana())).andExpect(status().isNotFound());
        org.mockito.Mockito.verifyNoInteractions(bots);
        // UUID que existe, mas é da sessão de outra pessoa: o serviço procura com o dono e não acha
        when(botSessionRepository.findIdByPublicId(SESSAO)).thenReturn(java.util.Optional.of(9L));
        when(bots.get(1L, 9L)).thenThrow(new app.ouvira.api.exception.NotFoundException("Sessão não encontrada."));
        mvc.perform(get("/api/bot/sessions/" + SESSAO).with(ana())).andExpect(status().isNotFound());
    }

    // ---- rotas internas do serviço bot/ ----

    @Test
    void rotasInternasExigemOSegredoDoRobo() throws Exception {
        mvc.perform(post("/api/internal/bot/claim")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/internal/bot/claim").header("X-Bot-Token", "errado")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/internal/bot/sessions/9/opt-out")).andExpect(status().isUnauthorized());
        verifyNoInteractions(bots);
    }

    @Test
    void claimDevolveASessaoOu204() throws Exception {
        when(bots.claim()).thenReturn(Optional.empty());
        mvc.perform(post("/api/internal/bot/claim").header("X-Bot-Token", "segredo-do-robo")).andExpect(status().isNoContent());
        when(bots.claim()).thenReturn(Optional.of(new BotInternalDtos.Claim(9L, "MEET", "https://meet.google.com/abc-defg-hij",
                "Ouvira Notetaker", "Daily", null, 90, 10)));
        mvc.perform(post("/api/internal/bot/claim").header("X-Bot-Token", "segredo-do-robo"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sessionId").value(9)).andExpect(jsonPath("$.maxMinutes").value(90));
    }

    @Test
    void statusAudioEOptOutDoRobo() throws Exception {
        when(bots.report(9L, "GRAVANDO", null)).thenReturn(new BotInternalDtos.Ack(false));
        mvc.perform(post("/api/internal/bot/sessions/9/status").header("X-Bot-Token", "segredo-do-robo")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"GRAVANDO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stop").value(false));

        MockMultipartFile file = new MockMultipartFile("file", "reuniao.webm", "audio/webm", new byte[] {1, 2});
        when(bots.receiveAudio(9L, file)).thenReturn(new BotInternalDtos.AudioReceipt(77L));
        mvc.perform(multipart("/api/internal/bot/sessions/9/audio").file(file).header("X-Bot-Token", "segredo-do-robo"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meetingId").value(77));

        mvc.perform(post("/api/internal/bot/sessions/9/opt-out").header("X-Bot-Token", "segredo-do-robo")).andExpect(status().isNoContent());
        mvc.perform(post("/api/internal/bot/sessions/9/speakers").header("X-Bot-Token", "segredo-do-robo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"turns\":[{\"name\":\"Davi Matos\",\"startMs\":0,\"endMs\":4000}]}"))
                .andExpect(status().isNoContent());
        verify(bots).reportSpeakers(9L, List.of(new BotInternalDtos.SpeakerTurn("Davi Matos", 0, 4000)));
        mvc.perform(post("/api/internal/bot/sessions/9/speakers").header("X-Bot-Token", "errado")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"turns\":[]}"))
                .andExpect(status().isUnauthorized());
        verify(bots).optOut(9L);
    }

    @Test
    void detalheLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/internal/bot/sessions/9/status").header("X-Bot-Token", "segredo-do-robo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"GRAVANDO\",\"detail\":\"" + "d".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O detalhe pode ter até 500 caracteres."));
    }
}
