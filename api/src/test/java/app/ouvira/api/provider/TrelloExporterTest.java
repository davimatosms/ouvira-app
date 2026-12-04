package app.ouvira.api.provider;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.provider.TaskExporter.*;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TrelloExporterTest {

    static final String BASE = "https://trello.test";
    static final String AUTH = "OAuth oauth_consumer_key=\"key1\", oauth_token=\"tok\"";
    MockRestServiceServer server;
    TrelloExporter exporter;

    @BeforeEach
    void setUp() {
        RestClient.Builder b = RestClient.builder();
        server = MockRestServiceServer.bindTo(b).build();
        exporter = new TrelloExporter(b, "key1", BASE);
    }

    static Payload payload(Content c) {
        return new Payload(c, "Daily", "https://app/reuniao?id=1", "Resumo da daily",
                List.of("Decisão A"), List.of(new TaskItem("Fazer Y", "Ana", LocalDate.of(2026, 12, 10)),
                new TaskItem("Fazer Z", null, null)));
    }

    @Test
    void disponivelSoComApiKey() {
        assertTrue(exporter.available());
        assertFalse(new TrelloExporter(RestClient.builder(), "", BASE).available());
    }

    @Test
    void urlDeAutorizacaoPedeTokenNoFragmentoEVoltaParaOFront() {
        String url = exporter.authorizationUrl("ignorado", "https://api/cb", "https://app/app/integracoes?tipo=trello");
        assertTrue(url.startsWith("https://trello.com/1/authorize?expiration=never&name=Ouvira&scope=read,write"));
        assertTrue(url.contains("key=key1"));
        assertTrue(url.contains("callback_method=fragment"));
        assertTrue(url.contains("return_url=https%3A%2F%2Fapp%2Fapp%2Fintegracoes%3Ftipo%3Dtrello"));
    }

    @Test
    void validaOTokenEDevolveONomeDaConta() {
        server.expect(requestTo(BASE + "/1/members/me?fields=fullName,username")).andExpect(header("Authorization", AUTH))
                .andRespond(withSuccess("{\"fullName\":\"Ana Lima\",\"username\":\"ana\"}", MediaType.APPLICATION_JSON));
        Connection c = exporter.connect("tok", "x");
        assertEquals("tok", c.accessToken());
        assertEquals("Ana Lima", c.account());
    }

    @Test
    void listaAsListasAbertasDeCadaQuadro() {
        server.expect(requestTo(BASE + "/1/members/me/boards?filter=open&fields=name&lists=open&list_fields=name"))
                .andRespond(withSuccess("[{\"name\":\"Produto\",\"lists\":[{\"id\":\"l1\",\"name\":\"A fazer\"},{\"id\":\"l2\",\"name\":\"Feito\"}]},{\"name\":\"Vazio\",\"lists\":[]}]", MediaType.APPLICATION_JSON));
        List<Target> t = exporter.targets("tok");
        assertEquals(2, t.size());
        assertEquals(new Target("l1", "A fazer", "Produto"), t.get(0));
    }

    @Test
    void criaUmCardPorTarefaComPrazo() {
        server.expect(requestTo(BASE + "/1/cards")).andExpect(method(HttpMethod.POST)).andExpect(header("Authorization", AUTH))
                .andExpect(jsonPath("$.idList").value("l1")).andExpect(jsonPath("$.name").value("Fazer Y"))
                .andExpect(jsonPath("$.due").value("2026-12-10T12:00:00.000Z"))
                .andExpect(jsonPath("$.desc").value(containsString("Responsável: Ana")))
                .andRespond(withSuccess("{\"shortUrl\":\"https://trello.com/c/1\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/1/cards")).andExpect(jsonPath("$.name").value("Fazer Z"))
                .andExpect(jsonPath("$.due").doesNotExist())
                .andRespond(withSuccess("{\"shortUrl\":\"https://trello.com/c/2\"}", MediaType.APPLICATION_JSON));
        Result r = exporter.export("tok", "l1", payload(Content.TAREFAS));
        assertEquals(2, r.created());
        assertEquals("https://trello.com/c/1", r.url());
        server.verify();
    }

    @Test
    void criaUmCardComOResumo() {
        server.expect(requestTo(BASE + "/1/cards")).andExpect(jsonPath("$.name").value("Daily"))
                .andExpect(jsonPath("$.desc").value(allOf(
                        containsString("Resumo da daily"),
                        containsString("- Decisão A"),
                        containsString("https://app/reuniao?id=1"))))
                .andRespond(withSuccess("{\"shortUrl\":\"https://trello.com/c/9\"}", MediaType.APPLICATION_JSON));
        assertEquals(1, exporter.export("tok", "l1", payload(Content.RESUMO)).created());
        server.verify();
    }
}
