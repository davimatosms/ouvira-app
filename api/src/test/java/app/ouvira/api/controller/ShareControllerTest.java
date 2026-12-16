package app.ouvira.api.controller;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.PublicRouteHeadersFilter;
import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.PublicShareResponse;
import app.ouvira.api.dto.SegmentResponse;
import app.ouvira.api.dto.ShareLinkResponse;
import app.ouvira.api.dto.ShareRequest;
import app.ouvira.api.dto.SpeakerResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.service.ShareService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(ShareController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class,
        PublicRouteHeadersFilter.class})
@TestPropertySource(properties = "ouvira.share.rate-limit-per-minute=3")
class ShareControllerTest {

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

    static final String TOKEN = "Zx3".repeat(14) + "q";   // 43 caracteres

    @Autowired MockMvc mvc;
    @MockitoBean ShareService shares;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    private static final java.util.concurrent.atomic.AtomicInteger IPS = new java.util.concurrent.atomic.AtomicInteger();

    /** O limitador guarda estado no contexto compartilhado: cada requisição pública usa um IP novo. */
    private static RequestPostProcessor ipNovo() {
        String ip = "10.0.0." + IPS.incrementAndGet();
        return r -> { r.setRemoteAddr(ip); return r; };
    }

    private static ResultActions publicHeaders(ResultActions r) throws Exception {
        return r.andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void donoCriaLink201() throws Exception {
        OffsetDateTime exp = OffsetDateTime.parse("2026-12-09T12:00:00Z");
        when(shares.create(eq(1L), eq(10L), eq(new ShareRequest(true, 7))))
                .thenReturn(new ShareLinkResponse("https://ouvira.app/c/#" + TOKEN, true, exp));
        mvc.perform(post("/api/meetings/" + u(10) + "/share").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"includeTranscript\":true,\"expiresInDays\":7}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://ouvira.app/c/#" + TOKEN))
                .andExpect(jsonPath("$.includeTranscript").value(true))
                .andExpect(jsonPath("$.expiresAt").exists());
    }

    @Test
    void semValidadeVaiNulo() throws Exception {
        when(shares.create(eq(1L), eq(10L), eq(new ShareRequest(false, null))))
                .thenReturn(new ShareLinkResponse("u", false, null));
        mvc.perform(post("/api/meetings/" + u(10) + "/share").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"includeTranscript\":false,\"expiresInDays\":null}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").doesNotExist());
    }

    @Test
    void validadeInvalida400() throws Exception {
        mvc.perform(post("/api/meetings/" + u(10) + "/share").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expiresInDays\":90}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A validade vai de 1 a 30 dias."));
        verify(shares, never()).create(anyLong(), anyLong(), any());
    }

    @Test
    void reuniaoNaoPronta409() throws Exception {
        when(shares.create(eq(1L), eq(10L), any())).thenThrow(new ConflictException("Só dá para compartilhar reuniões prontas."));
        mvc.perform(post("/api/meetings/" + u(10) + "/share").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    void getSemLink404EDeleteRevoga204() throws Exception {
        when(shares.get(1L, 10L)).thenThrow(new NotFoundException("Esta reunião não tem link ativo."));
        mvc.perform(get("/api/meetings/" + u(10) + "/share").with(ana())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/meetings/" + u(10) + "/share").with(ana())).andExpect(status().isNoContent());
        verify(shares).revoke(1L, 10L);
    }

    @Test
    void rotasDoDonoExigemLogin() throws Exception {
        mvc.perform(get("/api/meetings/" + u(10) + "/share")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/meetings/" + u(10) + "/share").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/meetings/" + u(10) + "/share")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicoSemLogin200ComHeaders() throws Exception {
        when(shares.open(TOKEN)).thenReturn(new PublicShareResponse("Planejamento", "geral",
                OffsetDateTime.parse("2026-12-01T13:00:00Z"), 600,
                List.of(new SpeakerResponse("SPEAKER_00", "Ana", "#0F766E")), "Resumo.", List.of("Decisão"),
                List.of(new PublicShareResponse.PublicTask("Confirmar", "Bruno", null, false, 10)),
                false, null, null));
        publicHeaders(mvc.perform(get("/api/public/share/" + TOKEN).with(ipNovo())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Planejamento"))
                .andExpect(jsonPath("$.speakers[0].color").value("#0F766E"))
                .andExpect(jsonPath("$.includeTranscript").value(false))
                .andExpect(jsonPath("$.segments").doesNotExist())
                .andExpect(jsonPath("$.tasks[0].id").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("@"))));
    }

    @Test
    void publicoIgnoraBearerInvalido() throws Exception {
        when(shares.open(TOKEN)).thenReturn(new PublicShareResponse("t", "geral", null, 1, List.of(), null,
                List.of(), List.of(), true, List.of(new SegmentResponse("SPEAKER_00", 0, 1, "oi")), null));
        mvc.perform(get("/api/public/share/" + TOKEN).header("Authorization", "Bearer vencido.invalido.x").with(ipNovo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segments[0].text").value("oi"));
    }

    @Test
    void publicoExpirado410ComCodigo() throws Exception {
        when(shares.open(TOKEN)).thenThrow(ShareLinkException.expired());
        publicHeaders(mvc.perform(get("/api/public/share/" + TOKEN).with(ipNovo())))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.status").value("erro"))
                .andExpect(jsonPath("$.code").value("SHARE_EXPIRED"))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void publicoInexistente404ComCodigo() throws Exception {
        when(shares.open(anyString())).thenThrow(ShareLinkException.notFound());
        publicHeaders(mvc.perform(get("/api/public/share/qualquer").with(ipNovo())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHARE_NOT_FOUND"));
    }

    @Test
    void publicoTemRateLimitPorIp() throws Exception {
        when(shares.open(anyString())).thenThrow(ShareLinkException.notFound());
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/public/share/x" + i).with(r -> { r.setRemoteAddr("10.9.9.9"); return r; }))
                    .andExpect(status().isNotFound());
        }
        publicHeaders(mvc.perform(get("/api/public/share/x").with(r -> { r.setRemoteAddr("10.9.9.9"); return r; })))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("SHARE_RATE_LIMITED"));
        mvc.perform(get("/api/public/share/x").with(r -> { r.setRemoteAddr("10.9.9.10"); return r; }))
                .andExpect(status().isNotFound());
    }
}
