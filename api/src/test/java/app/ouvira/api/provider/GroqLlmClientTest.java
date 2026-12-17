package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.LlmRateLimitException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GroqLlmClientTest {

    static final String OK_JSON = "{\"summaryMd\":\"Resumo\",\"decisions\":[\"D1\"],"
            + "\"tasks\":[{\"text\":\"T1\",\"owner\":\"Ana\",\"due\":null,\"startSec\":12}]}";

    MockRestServiceServer server;
    GroqLlmClient client;
    List<Long> sleeps = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GroqLlmClient(builder, new ObjectMapper(), Validation.buildDefaultValidatorFactory().getValidator(),
                "chave-teste", "modelo-x", sleeps::add, org.mockito.Mockito.mock(app.ouvira.api.service.GroqQuotaService.class));
    }

    static String completion(String content) {
        try {
            return new ObjectMapper().writeValueAsString(java.util.Map.of("choices",
                    List.of(java.util.Map.of("message", java.util.Map.of("role", "assistant", "content", content)))));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void enviaJsonObjectEModeloEDevolveObjetoValidado() {
        server.expect(requestTo(GroqLlmClient.URL))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer chave-teste"))
                .andExpect(jsonPath("$.model").value("modelo-x"))
                .andExpect(jsonPath("$.response_format.type").value("json_object"))
                .andExpect(jsonPath("$.temperature").value(0.2))
                .andExpect(jsonPath("$.messages[0].content").value("prompt"))
                .andRespond(withSuccess(completion(OK_JSON), MediaType.APPLICATION_JSON));

        MeetingSummary r = client.structured("prompt", MeetingSummary.class);

        assertEquals("Resumo", r.summaryMd());
        assertEquals(12, r.tasks().get(0).startSec());
        server.verify();
    }

    @Test
    void jsonInvalidoFazUmaNovaTentativaComOErro() {
        server.expect(requestTo(GroqLlmClient.URL))
                .andRespond(withSuccess(completion("{\"summaryMd\":\"\",\"decisions\":[],\"tasks\":[]}"),
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(GroqLlmClient.URL))
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.messages[2].content").value(org.hamcrest.Matchers.containsString("summaryMd")))
                .andRespond(withSuccess(completion(OK_JSON), MediaType.APPLICATION_JSON));

        assertEquals("Resumo", client.structured("prompt", MeetingSummary.class).summaryMd());
        server.verify();
    }

    @Test
    void jsonInvalidoDuasVezesLancaExcecao() {
        for (int i = 0; i < 2; i++) {
            server.expect(requestTo(GroqLlmClient.URL))
                    .andRespond(withSuccess(completion("isso não é json"), MediaType.APPLICATION_JSON));
        }
        assertThrows(LlmException.class, () -> client.structured("prompt", MeetingSummary.class));
        server.verify();
    }

    @Test
    void erro429RespeitaRetryAfterEDepoisFunciona() {
        server.expect(requestTo(GroqLlmClient.URL)).andRespond(
                withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "7"));
        server.expect(requestTo(GroqLlmClient.URL))
                .andRespond(withSuccess(completion(OK_JSON), MediaType.APPLICATION_JSON));

        assertEquals("Resumo", client.structured("prompt", MeetingSummary.class).summaryMd());
        assertEquals(List.of(7L), sleeps);
    }

    @Test
    void erro429TresVezesLancaExcecaoDeLimite() {
        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(GroqLlmClient.URL)).andRespond(
                    withStatus(HttpStatus.TOO_MANY_REQUESTS).header("retry-after", "2"));
        }
        assertThrows(LlmRateLimitException.class, () -> client.structured("prompt", MeetingSummary.class));
        assertEquals(List.of(2L, 2L), sleeps);
        server.verify();
    }

    @Test
    void outroErroHttpLancaExcecao() {
        server.expect(requestTo(GroqLlmClient.URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThrows(LlmException.class, () -> client.structured("prompt", MeetingSummary.class));
    }

    static final String JSON_FAILED = "{\"error\":{\"message\":\"Failed to generate JSON. Please adjust your prompt.\","
            + "\"type\":\"invalid_request_error\",\"code\":\"json_validate_failed\","
            + "\"failed_generation\":\"texto da reunião\"}}";

    @Test
    void jsonValidateFailedPedeDeNovoSemOModoJson() {
        server.expect(requestTo(GroqLlmClient.URL))
                .andExpect(jsonPath("$.response_format.type").value("json_object"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(JSON_FAILED));
        server.expect(requestTo(GroqLlmClient.URL))
                .andExpect(jsonPath("$.response_format").doesNotExist())
                .andExpect(jsonPath("$.messages[0].content").value("prompt"))
                .andRespond(withSuccess(completion("```json\n" + OK_JSON + "\n```"), MediaType.APPLICATION_JSON));

        assertEquals("Resumo", client.structured("prompt", MeetingSummary.class).summaryMd());
        server.verify();
    }

    @Test
    void erro400DizOCodigoDaGroqSemOTextoGerado() {
        server.expect(requestTo(GroqLlmClient.URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Please reduce the length of the messages\",\"code\":\"context_length_exceeded\"}}"));

        LlmException e = assertThrows(LlmException.class, () -> client.structured("prompt", MeetingSummary.class));
        assertEquals("A Groq respondeu com erro HTTP 400 (context_length_exceeded).", e.getMessage());
        assertEquals(new GroqLlmClient.GroqError("json_validate_failed", "Failed to generate JSON. Please adjust your prompt."),
                client.groqError(JSON_FAILED));
        assertEquals(new GroqLlmClient.GroqError("", ""), client.groqError("não é json"));
        server.verify();
    }
}
