package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.ClockConfig;
import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.AdminFeedbackResponse;
import app.ouvira.api.dto.AdminMetricsResponse;
import app.ouvira.api.dto.InviteResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Invite;
import app.ouvira.api.service.AdminMetricsService;
import app.ouvira.api.service.AdminWaitlistService;
import app.ouvira.api.dto.AdminWaitlistResponse;
import app.ouvira.api.service.FeedbackService;
import app.ouvira.api.service.InviteService;
import app.ouvira.api.service.JwtService;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Acesso de admin com JWT de verdade: o papel vem do e-mail do token conferido contra ouvira.admin.emails. */
@WebMvcTest(value = AdminController.class, properties = "ouvira.admin.emails=Admin@Ouvira.app, outra@ouvira.app")
@Import({WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class,
        JwtService.class, ClockConfig.class})
class AdminControllerTest {

    static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @MockitoBean InviteService invites;
    @MockitoBean FeedbackService feedback;
    @MockitoBean AdminMetricsService metrics;
    @MockitoBean AdminWaitlistService waitlist;

    private String bearer(long id, String email) throws Exception {
        AppUser u = new AppUser(email);
        Field f = AppUser.class.getDeclaredField("id");
        f.setAccessible(true);
        f.set(u, id);
        return "Bearer " + jwt.issue(u);
    }

    private static InviteResponse invite(long id, Invite.Status status, String link) {
        return new InviteResponse(id, "ana@x.com", status, NOW, NOW.plusSeconds(3600), NOW, null, null, link, null);
    }

    @Test
    void semTokenDa401() throws Exception {
        mvc.perform(get("/api/admin/invites")).andExpect(status().isUnauthorized());
        verifyNoInteractions(invites);
    }

    @Test
    void usuarioComumRecebe404ComoRotaInexistente() throws Exception {
        mvc.perform(get("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, bearer(2, "comum@x.com")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("erro"))
                .andExpect(jsonPath("$.message").value("Rota não encontrada."));
        verifyNoInteractions(invites);
    }

    @Test
    void adminConvidaN() throws Exception {
        when(invites.inviteNext(2)).thenReturn(List.of(invite(1, Invite.Status.PENDING, "https://ouvira.app/entrar?convite=X")));
        mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, bearer(1, "admin@ouvira.app"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invited[0].status").value("PENDING"))
                .andExpect(jsonPath("$.invited[0].link").value("https://ouvira.app/entrar?convite=X"))
                .andExpect(jsonPath("$.invited[0].email").value("ana@x.com"));
    }

    @Test
    void adminConvidaUmEmail() throws Exception {
        String admin = bearer(1, "admin@ouvira.app");
        when(invites.inviteEmail("ana@x.com")).thenReturn(invite(3, Invite.Status.PENDING, "https://ouvira.app/entrar?convite=Y"));
        mvc.perform(post("/api/admin/invites/email").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"ana@x.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.link").value("https://ouvira.app/entrar?convite=Y"));
        for (String body : List.of("{}", "{\"email\":\"\"}", "{\"email\":\"nao-e-email\"}")) {
            mvc.perform(post("/api/admin/invites/email").header(HttpHeaders.AUTHORIZATION, admin)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/admin/invites/email").header(HttpHeaders.AUTHORIZATION, bearer(2, "comum@x.com"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"ana@x.com\"}"))
                .andExpect(status().isNotFound());
        verify(invites, times(1)).inviteEmail(any());
    }

    @Test
    void countForaDoIntervaloDa400() throws Exception {
        String admin = bearer(1, "outra@ouvira.app");
        for (String body : List.of("{\"count\":0}", "{\"count\":201}", "{}")) {
            mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":201}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Convide no máximo 200 pessoas por vez."));
        verifyNoInteractions(invites);
    }

    @Test
    void listaFiltraPorStatusEStatusInvalidoDa400() throws Exception {
        String admin = bearer(1, "admin@ouvira.app");
        when(invites.list(Invite.Status.PENDING)).thenReturn(List.of(invite(1, Invite.Status.PENDING, null)));
        mvc.perform(get("/api/admin/invites?status=pending").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].link").doesNotExist());
        mvc.perform(get("/api/admin/invites?status=xpto").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reenviarERevogar() throws Exception {
        String admin = bearer(1, "admin@ouvira.app");
        when(invites.resend(5)).thenReturn(invite(5, Invite.Status.PENDING, "link-novo"));
        when(invites.revoke(6)).thenThrow(new ConflictException("Este convite já foi usado."));

        mvc.perform(post("/api/admin/invites/5/resend").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.link").value("link-novo"));
        mvc.perform(post("/api/admin/invites/6/revoke").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Este convite já foi usado."));
    }

    @Test
    void feedbackSoParaAdmin() throws Exception {
        mvc.perform(get("/api/admin/feedback")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/feedback").header(HttpHeaders.AUTHORIZATION, bearer(2, "comum@x.com")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(feedback);
    }

    @Test
    void listaFeedback() throws Exception {
        when(feedback.latest(20)).thenReturn(List.of(new AdminFeedbackResponse(1, 7, "ana@x.com", "ótimo", 5, null, "meeting", NOW)));
        mvc.perform(get("/api/admin/feedback?limit=20").header(HttpHeaders.AUTHORIZATION, bearer(1, "admin@ouvira.app")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userEmail").value("ana@x.com"))
                .andExpect(jsonPath("$[0].rating").value(5));
        verify(feedback).latest(any());
    }

    private static AdminMetricsResponse sampleMetrics() {
        return new AdminMetricsResponse(7, NOW.minusSeconds(7 * 86400), NOW,
                new AdminMetricsResponse.Users(12, 3, 5),
                new AdminMetricsResponse.Meetings(10, Map.of("DONE", 8L, "FAILED", 2L), Map.of("upload", 10L),
                        Map.of("AUDIO_INVALID", 2L), 0.8),
                new AdminMetricsResponse.Processing(60.0, 50.0, 120.0, 12.5, 1, 30L),
                new AdminMetricsResponse.Usage(100.0, 600, 28800),
                new AdminMetricsResponse.FeedbackStats(4, 4.5, List.of(
                        new AdminMetricsResponse.FeedbackByContext("/app/agenda/", 3, 4.5),
                        new AdminMetricsResponse.FeedbackByContext(null, 1, null))),
                new AdminMetricsResponse.Waitlist(9, 7, NOW),
                List.of(new AdminMetricsResponse.Day(LocalDate.parse("2026-12-02"), 3, 2, 1, 1)));
    }

    @Test
    void metricasSemTokenDa401() throws Exception {
        mvc.perform(get("/api/admin/metrics")).andExpect(status().isUnauthorized());
        verifyNoInteractions(metrics);
    }

    @Test
    void metricasUsuarioComumDa404() throws Exception {
        mvc.perform(get("/api/admin/metrics").header(HttpHeaders.AUTHORIZATION, bearer(2, "comum@x.com")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(metrics);
    }

    @Test
    void metricasAdminRecebeOFormato() throws Exception {
        when(metrics.metrics(30)).thenReturn(sampleMetrics());
        mvc.perform(get("/api/admin/metrics?days=30").header(HttpHeaders.AUTHORIZATION, bearer(1, "admin@ouvira.app")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users.total").value(12))
                .andExpect(jsonPath("$.waitlist.external").value(7))
                .andExpect(jsonPath("$.meetings.successRate").value(0.8))
                .andExpect(jsonPath("$.meetings.failuresByErrorCode.AUDIO_INVALID").value(2))
                .andExpect(jsonPath("$.processing.p95Seconds").value(120.0))
                .andExpect(jsonPath("$.usage.groqAudioDailyQuotaSeconds").value(28800))
                .andExpect(jsonPath("$.feedback.avgRating").value(4.5))
                .andExpect(jsonPath("$.feedback.byContext[0].context").value("/app/agenda/"))
                .andExpect(jsonPath("$.feedback.byContext[0].count").value(3))
                .andExpect(jsonPath("$.daily[0].date").value("2026-12-02"));
    }

    @Test
    void listaDeEsperaSoParaAdmin() throws Exception {
        mvc.perform(get("/api/admin/waitlist").header(HttpHeaders.AUTHORIZATION, bearer(2, "comum@x.com")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(waitlist);

        when(waitlist.page(20, 40)).thenReturn(new AdminWaitlistResponse(41, 20, 40, java.util.List.of(
                new AdminWaitlistResponse.Entry(9, "bia@z.com", "tabnews", "post", "beta-dez", "tabnews.com.br", NOW, null,
                        false, "PENDING", 3)),
                java.util.List.of(new AdminWaitlistResponse.SourceCount("tabnews", 30, 12))));
        mvc.perform(get("/api/admin/waitlist?limit=20&offset=40").header(HttpHeaders.AUTHORIZATION, bearer(1, "admin@ouvira.app")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(41))
                .andExpect(jsonPath("$.entries[0].email").value("bia@z.com"))
                .andExpect(jsonPath("$.entries[0].team").value(false))
                .andExpect(jsonPath("$.entries[0].inviteStatus").value("PENDING"))
                .andExpect(jsonPath("$.entries[0].utmCampaign").value("beta-dez"))
                .andExpect(jsonPath("$.bySource[0].source").value("tabnews"))
                .andExpect(jsonPath("$.bySource[0].confirmed").value(12));
    }
}
