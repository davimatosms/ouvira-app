package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.AskUnavailableException;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.LlmRateLimitException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.dto.AskHistoryResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.service.AskHistoryService;
import app.ouvira.api.service.AskService;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(AskController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
@TestPropertySource(properties = "ouvira.ask.rate-limit-per-minute=3")
class AskControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean AskService asks;
    @MockitoBean AskHistoryService history;

    private static RequestPostProcessor user(long id) {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(id, "u" + id + "@x.com"), null, List.of()));
    }

    private org.springframework.test.web.servlet.ResultActions ask(RequestPostProcessor who, String body) throws Exception {
        return mvc.perform(post("/api/ask").with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void respondeComTextoECitacoesUsandoOIdDoToken() throws Exception {
        when(asks.ask(eq(7L), eq("Qual o prazo?"))).thenReturn(new AskResponse("26/12.",
                List.of(new AskResponse.Citation("10", "Planejamento", 75, "Decidimos manter o prazo."))));
        ask(user(7), "{\"question\":\"Qual o prazo?\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("26/12."))
                .andExpect(jsonPath("$.citations[0].meetingId").value("10"))
                .andExpect(jsonPath("$.citations[0].meetingTitle").value("Planejamento"))
                .andExpect(jsonPath("$.citations[0].startSec").value(75))
                .andExpect(jsonPath("$.citations[0].quote").value("Decidimos manter o prazo."));
    }

    @Test
    void semLoginDa401() throws Exception {
        mvc.perform(post("/api/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"oi\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(asks);
    }

    @Test
    void perguntaVaziaOuGrandeDemaisDa400EmPortugues() throws Exception {
        ask(user(8), "{\"question\":\"  \"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escreva a sua pergunta."));
        ask(user(8), "{\"question\":\"" + "a".repeat(501) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A pergunta pode ter no máximo 500 caracteres."));
        verifyNoInteractions(asks);
    }

    @Test
    void cotaDaGroqEFalhasViramErrosClaros() throws Exception {
        when(asks.ask(eq(9L), eq("a")))
                .thenThrow(new AskUnavailableException("A cota gratuita de IA de hoje acabou. Tente de novo amanhã."))
                .thenThrow(new LlmRateLimitException("x"))
                .thenThrow(new LlmException("y"));
        ask(user(9), "{\"question\":\"a\"}").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("A cota gratuita de IA de hoje acabou. Tente de novo amanhã."));
        ask(user(9), "{\"question\":\"a\"}").andExpect(status().isTooManyRequests());
        ask(user(9), "{\"question\":\"a\"}").andExpect(status().isBadGateway());
    }

    @Test
    void limitePorUsuarioDa429SemAfetarOutraPessoa() throws Exception {
        when(asks.ask(anyLong(), any())).thenReturn(new AskResponse("ok", List.of()));
        for (int i = 0; i < 3; i++) ask(user(11), "{\"question\":\"a\"}").andExpect(status().isOk());
        ask(user(11), "{\"question\":\"a\"}").andExpect(status().isTooManyRequests());
        ask(user(12), "{\"question\":\"a\"}").andExpect(status().isOk());
    }

    @Test
    void historicoListaSoDeQuemEstaLogadoENaoGastaOLimite() throws Exception {
        when(history.list(13L, null)).thenReturn(List.of(new AskHistoryResponse("4", "Qual o prazo?", "26/12.",
                List.of(new AskResponse.Citation("10", "Planejamento", 75, "Prazo mantido.")), OffsetDateTime.now())));
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/ask/history").with(user(13))).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value("4"))
                    .andExpect(jsonPath("$[0].question").value("Qual o prazo?"))
                    .andExpect(jsonPath("$[0].citations[0].meetingId").value("10"));
        }
        mvc.perform(get("/api/ask/history").param("limit", "5").with(user(13))).andExpect(status().isOk());
        verify(history).list(13L, 5);
        mvc.perform(get("/api/ask/history")).andExpect(status().isUnauthorized());
    }

    @Test
    void apagarPerguntaDeOutraPessoaDa404() throws Exception {
        mvc.perform(delete("/api/ask/history/4").with(user(13))).andExpect(status().isNoContent());
        verify(history).delete(13L, "4");
        doThrow(new NotFoundException("Pergunta não encontrada.")).when(history).delete(14L, "4");
        mvc.perform(delete("/api/ask/history/4").with(user(14))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Pergunta não encontrada."));
    }
}
