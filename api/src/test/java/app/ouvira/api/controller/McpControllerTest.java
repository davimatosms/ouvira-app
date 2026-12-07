package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.McpServer;
import app.ouvira.api.service.McpTokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(McpController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
@TestPropertySource(properties = {"ouvira.mcp.rate-limit-per-minute=3"})
class McpControllerTest {

    static final String PING = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean McpServer server;
    @MockitoBean McpTokenService tokens;

    private ResultActions send(String token, String body) throws Exception {
        var req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/mcp").contentType(MediaType.APPLICATION_JSON).accept("application/json", "text/event-stream").content(body);
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req);
    }

    @Test
    void semTokenOuComTokenRevogadoDa401ComWwwAuthenticate() throws Exception {
        when(tokens.authenticate("ouv_revogado")).thenReturn(Optional.empty());
        send(null, PING).andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer realm=\"ouvira\""));
        send("ouv_revogado", PING).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Token inválido ou revogado. Crie outro em Conta > Conectar ao Claude / ChatGPT."));
        // um JWT do app também não vale aqui
        send("eyJhbGciOiJIUzI1NiJ9.e30.x", PING).andExpect(status().isUnauthorized());
        verifyNoInteractions(server);
    }

    @Test
    void comTokenValidoEncaminhaAoServidorComODonoDoToken() throws Exception {
        when(tokens.authenticate("ouv_bom")).thenReturn(Optional.of(42L));
        when(server.handle(eq(42L), any())).thenReturn(Optional.of(mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{}}")));
        send("ouv_bom", PING).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/json"))
                .andExpect(jsonPath("$.id").value(1));
        verify(server).handle(42L, PING);
    }

    @Test
    void notificacaoVolta202SemCorpoEJsonInvalidoVolta400() throws Exception {
        when(tokens.authenticate("ouv_bom")).thenReturn(Optional.of(42L));
        when(server.handle(eq(42L), eq("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))).thenReturn(Optional.empty());
        send("ouv_bom", "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}").andExpect(status().isAccepted());

        when(server.handle(eq(42L), eq("lixo"))).thenReturn(Optional.of(new McpServer(null, mapper).error(null, McpServer.PARSE_ERROR, "JSON inválido.")));
        send("ouv_bom", "lixo").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32700));
    }

    @Test
    void getEDeleteNaoSaoSuportados() throws Exception {
        mvc.perform(get("/mcp")).andExpect(status().isMethodNotAllowed()).andExpect(header().string("Allow", "POST"));
        mvc.perform(delete("/mcp")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void limitePorTokenDa429SemAfetarOutroToken() throws Exception {
        when(tokens.authenticate(any())).thenReturn(Optional.of(1L));
        when(server.handle(eq(1L), any())).thenReturn(Optional.of(mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{}}")));
        for (int i = 0; i < 3; i++) send("ouv_a", PING).andExpect(status().isOk());
        send("ouv_a", PING).andExpect(status().isTooManyRequests());
        send("ouv_b", PING).andExpect(status().isOk());
    }
}
