package app.ouvira.api.provider;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.provider.TaskExporter.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

class SlackExporterTest {

    static final String BASE = "https://slack.test";
    MockRestServiceServer server;
    SlackExporter exporter;

    @BeforeEach
    void setUp() {
        RestClient.Builder b = RestClient.builder();
        server = MockRestServiceServer.bindTo(b).build();
        exporter = new SlackExporter(b, "cid", "csecret", BASE);
    }

    static Payload payload(Content c) {
        return new Payload(c, "Daily", "https://app/reuniao?id=1", "**Foco** da semana\n- item",
                List.of("Decisão A"), List.of(new TaskItem("Fazer Y", "Ana", LocalDate.of(2026, 12, 10))));
    }

    @Test
    void disponivelSoComClientIdESecret() {
        assertTrue(exporter.available());
        assertFalse(new SlackExporter(RestClient.builder(), "", "", BASE).available());
    }

    @Test
    void urlDeAutorizacaoPedeOsEscoposMinimos() {
        String url = exporter.authorizationUrl("st", "https://api/cb", "x");
        assertTrue(url.startsWith("https://slack.com/oauth/v2/authorize?client_id=cid"));
        assertTrue(url.contains("scope=chat%3Awrite%2Cchat%3Awrite.public%2Cchannels%3Aread"));
        assertTrue(url.endsWith("state=st"));
    }

    @Test
    void trocaOCodePeloToken() {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", "cid");
        form.add("client_secret", "csecret");
        form.add("code", "c1");
        form.add("redirect_uri", "https://api/cb");
        server.expect(requestTo(BASE + "/api/oauth.v2.access")).andExpect(content().formData(form))
                .andRespond(withSuccess("{\"ok\":true,\"access_token\":\"xoxb-1\",\"team\":{\"name\":\"Acme\"}}", MediaType.APPLICATION_JSON));
        Connection c = exporter.connect("c1", "https://api/cb");
        assertEquals("xoxb-1", c.accessToken());
        assertEquals("Acme", c.account());
    }

    @Test
    void erroDoSlackNoCodeViraFalha() {
        server.expect(requestTo(BASE + "/api/oauth.v2.access"))
                .andRespond(withSuccess("{\"ok\":false,\"error\":\"invalid_code\"}", MediaType.APPLICATION_JSON));
        assertEquals(Kind.FAILED, assertThrows(IntegrationProviderException.class, () -> exporter.connect("c1", "x")).getKind());
    }

    @Test
    void listaCanaisSeguindoOCursor() {
        server.expect(requestTo(BASE + "/api/conversations.list?types=public_channel&exclude_archived=true&limit=200"))
                .andExpect(header("Authorization", "Bearer xoxb-1"))
                .andRespond(withSuccess("{\"ok\":true,\"channels\":[{\"id\":\"C1\",\"name\":\"geral\"}],\"response_metadata\":{\"next_cursor\":\"abc\"}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/api/conversations.list?types=public_channel&exclude_archived=true&limit=200&cursor=abc"))
                .andRespond(withSuccess("{\"ok\":true,\"channels\":[{\"id\":\"C2\",\"name\":\"time\"}],\"response_metadata\":{\"next_cursor\":\"\"}}", MediaType.APPLICATION_JSON));
        List<Target> t = exporter.targets("xoxb-1");
        assertEquals(List.of("#geral", "#time"), t.stream().map(Target::name).toList());
        server.verify();
    }

    @Test
    void postaOResumoNoCanalEmMrkdwn() {
        server.expect(requestTo(BASE + "/api/chat.postMessage")).andExpect(header("Authorization", "Bearer xoxb-1"))
                .andExpect(jsonPath("$.channel").value("C1"))
                .andExpect(jsonPath("$.text").value(allOf(
                        startsWith("*Daily*"),
                        containsString("*Foco* da semana"),
                        containsString("• item"),
                        containsString("• Decisão A"),
                        containsString("<https://app/reuniao?id=1|Abrir no Ouvira>"))))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));
        assertEquals(1, exporter.export("xoxb-1", "C1", payload(Content.RESUMO)).created());
        server.verify();
    }

    @Test
    void postaAsTarefas() {
        server.expect(requestTo(BASE + "/api/chat.postMessage"))
                .andExpect(jsonPath("$.text").value(containsString("• Fazer Y (Ana) até 2026-12-10")))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));
        exporter.export("xoxb-1", "C1", payload(Content.TAREFAS));
        server.verify();
    }

    @Test
    void errosDoSlackSaoTraduzidos() {
        for (var e : Map.of("token_revoked", Kind.AUTH, "channel_not_found", Kind.BAD_TARGET,
                "ratelimited", Kind.RATE_LIMIT, "fatal_error", Kind.FAILED).entrySet()) {
            server.reset();
            server.expect(requestTo(BASE + "/api/chat.postMessage"))
                    .andRespond(withSuccess("{\"ok\":false,\"error\":\"" + e.getKey() + "\"}", MediaType.APPLICATION_JSON));
            assertEquals(e.getValue(), assertThrows(IntegrationProviderException.class,
                    () -> exporter.export("t", "C1", payload(Content.RESUMO))).getKind(), e.getKey());
        }
    }
}
