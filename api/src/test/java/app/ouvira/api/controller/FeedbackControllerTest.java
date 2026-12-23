package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.FeedbackRequest;
import app.ouvira.api.dto.FeedbackResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.service.FeedbackService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(value = FeedbackController.class, properties = "ouvira.feedback.rate-limit-per-minute=3")
@Import({WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
class FeedbackControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean FeedbackService service;

    static RequestPostProcessor user(long id) {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(id, "u" + id + "@x.com"), null, List.of()));
    }

    @Test
    void criaComTodosOsCampos() throws Exception {
        when(service.create(eq(1L), any())).thenReturn(
                new FeedbackResponse(9, "Gostei", 4, java.util.UUID.fromString("00000000-0000-4000-8000-000000000003"), "meeting", Instant.parse("2026-12-02T12:00:00Z")));
        mvc.perform(post("/api/feedback").with(user(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Gostei\",\"rating\":4,\"meetingId\":\"00000000-0000-4000-8000-000000000003\",\"context\":\"meeting\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.context").value("meeting"))
                .andExpect(jsonPath("$.meetingId").value("00000000-0000-4000-8000-000000000003"));
        verify(service).create(1L, new FeedbackRequest("Gostei", 4, "00000000-0000-4000-8000-000000000003", "meeting"));
    }

    @Test
    void semLoginDa401() throws Exception {
        mvc.perform(post("/api/feedback").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"oi\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validacoes() throws Exception {
        String longo = "a".repeat(2001);
        long uid = 20; // um usuário por caso, para não bater no limite por minuto
        for (String[] c : new String[][] {
                {"{\"text\":\"  \"}", "Dê uma nota ou escreva seu feedback."},
                {"{\"context\":\"/app/agenda/\"}", "Dê uma nota ou escreva seu feedback."},
                {"{\"text\":\"" + longo + "\"}", "O feedback pode ter até 2000 caracteres."},
                {"{\"text\":\"oi\",\"rating\":6}", "A nota vai de 1 a 5."},
                {"{\"text\":\"oi\",\"rating\":0}", "A nota vai de 1 a 5."},
                {"{\"text\":\"oi\",\"context\":\"" + "c".repeat(101) + "\"}", "O contexto pode ter até 100 caracteres."}}) {
            mvc.perform(post("/api/feedback").with(user(uid++)).contentType(MediaType.APPLICATION_JSON).content(c[0]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(c[1]));
        }
        verifyNoInteractions(service);
    }

    @Test
    void notaSemTextoETextoSemNotaPassam() throws Exception {
        mvc.perform(post("/api/feedback").with(user(40)).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":2}"))
                .andExpect(status().isCreated());
        // o corpo que a extensão manda
        mvc.perform(post("/api/feedback").with(user(40)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"oi\",\"context\":\"extensao 0.3.0 · meet\"}"))
                .andExpect(status().isCreated());
        verify(service).create(40L, new FeedbackRequest(null, 2, null, null));
        verify(service).create(40L, new FeedbackRequest("oi", null, null, "extensao 0.3.0 · meet"));
    }

    @Test
    void contextoSoAceitaChaveCurta() throws Exception {
        long uid = 500;
        for (String ok : List.of("app", "meeting", "/app", "/app/", "/app/reuniao/", "/app/integracoes/", "extensao 0.3.0 · meet",
                "extensao 0.3.0 · fora de reunião", "")) {
            mvc.perform(post("/api/feedback").with(user(uid++)).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"rating\":3,\"context\":\"" + ok + "\"}")).andExpect(status().isCreated());
        }
        for (String ruim : List.of("https://ouvira.app/app/", "/app/reuniao/?id=3f2b8c1e", "/app/reuniao/3f2b8c1e-0000/", "Reunião com cliente",
                "extensao 0.3.0 · https://meet.google.com/abc")) {
            mvc.perform(post("/api/feedback").with(user(uid++)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":3,\"context\":\"" + ruim + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("O contexto precisa ser o nome curto de uma tela."));
        }
    }

    @Test
    void limiteDaPerguntaNaoGastaOsEnvios() throws Exception {
        when(service.claimPrompt(42L)).thenReturn(new app.ouvira.api.dto.FeedbackPromptResponse(false));
        for (int i = 0; i < 3; i++) mvc.perform(post("/api/feedback/prompt").with(user(42))).andExpect(status().isOk());
        mvc.perform(post("/api/feedback/prompt").with(user(42))).andExpect(status().isTooManyRequests());
        mvc.perform(post("/api/feedback").with(user(42)).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":3}"))
                .andExpect(status().isCreated());
    }

    @Test
    void pedeParaAbrirAPergunta() throws Exception {
        when(service.claimPrompt(41L)).thenReturn(new app.ouvira.api.dto.FeedbackPromptResponse(true));
        mvc.perform(post("/api/feedback/prompt").with(user(41))).andExpect(status().isOk())
                .andExpect(jsonPath("$.show").value(true));
        mvc.perform(post("/api/feedback/prompt")).andExpect(status().isUnauthorized());
    }

    @Test
    void reuniaoDeOutroDa404() throws Exception {
        when(service.create(eq(3L), any())).thenThrow(new NotFoundException("Reunião não encontrada."));
        mvc.perform(post("/api/feedback").with(user(3)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"oi\",\"meetingId\":99}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void limitePorUsuarioDa429() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/feedback").with(user(4)).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"oi\"}"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(post("/api/feedback").with(user(4)).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"oi\"}"))
                .andExpect(status().isTooManyRequests());
        // outro usuário não é afetado
        mvc.perform(post("/api/feedback").with(user(5)).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"oi\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void listaSoOsFeedbacksDeQuemEstaLogado() throws Exception {
        when(service.mine(1L)).thenReturn(List.of(
                new FeedbackResponse(9, "Gostei", 4, null, "/app/", Instant.parse("2026-12-02T12:00:00Z"))));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/feedback").with(user(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rating").value(4))
                .andExpect(jsonPath("$[0].text").value("Gostei"))
                .andExpect(jsonPath("$[0].context").value("/app/"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-02T12:00:00Z"));
        verify(service).mine(1L);
    }

    @Test
    void listaSemLoginDa401() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/feedback"))
                .andExpect(status().isUnauthorized());
    }
}
