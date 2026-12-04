package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.provider.TaskExporter.*;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class NotionExporterTest {

    static final String BASE = "https://notion.test";
    MockRestServiceServer server;
    NotionExporter exporter;

    @BeforeEach
    void setUp() {
        RestClient.Builder b = RestClient.builder();
        server = MockRestServiceServer.bindTo(b).build();
        exporter = new NotionExporter(b, "cid", "csecret", BASE);
    }

    static Payload payload(Content c) {
        return new Payload(c, "Daily", "https://app/reuniao?id=1", "Resumo.\n- ponto um\n## Seção",
                List.of("Decidimos X"), List.of(new TaskItem("Fazer Y", "Ana", LocalDate.of(2026, 12, 10))));
    }

    @Test
    void disponivelSoComClientIdESecret() {
        assertTrue(exporter.available());
        assertFalse(new NotionExporter(RestClient.builder(), "", "s", BASE).available());
        assertFalse(new NotionExporter(RestClient.builder(), "c", "", BASE).available());
    }

    @Test
    void urlDeAutorizacaoLevaClientIdCallbackEState() {
        String url = exporter.authorizationUrl("st", "https://api/cb", "https://app/x");
        assertTrue(url.startsWith("https://api.notion.com/v1/oauth/authorize?client_id=cid&response_type=code&owner=user"));
        assertTrue(url.contains("redirect_uri=https%3A%2F%2Fapi%2Fcb"));
        assertTrue(url.endsWith("state=st"));
    }

    @Test
    void trocaOCodePeloTokenComBasicAuth() {
        server.expect(requestTo(BASE + "/v1/oauth/token")).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic Y2lkOmNzZWNyZXQ="))
                .andExpect(jsonPath("$.grant_type").value("authorization_code"))
                .andExpect(jsonPath("$.code").value("abc"))
                .andRespond(withSuccess("{\"access_token\":\"secret_tok\",\"workspace_name\":\"Minha Equipe\"}", MediaType.APPLICATION_JSON));
        Connection c = exporter.connect("abc", "https://api/cb");
        assertEquals("secret_tok", c.accessToken());
        assertEquals("Minha Equipe", c.account());
        server.verify();
    }

    @Test
    void listaDatabases() {
        server.expect(requestTo(BASE + "/v1/search")).andExpect(header("Authorization", "Bearer tok"))
                .andExpect(header("Notion-Version", "2022-06-28"))
                .andExpect(jsonPath("$.filter.value").value("database"))
                .andRespond(withSuccess("{\"results\":[{\"id\":\"db1\",\"title\":[{\"plain_text\":\"Tarefas\"}]},{\"id\":\"db2\",\"title\":[]}]}", MediaType.APPLICATION_JSON));
        List<Target> t = exporter.targets("tok");
        assertEquals("Tarefas", t.get(0).name());
        assertEquals("Database sem nome", t.get(1).name());
    }

    @Test
    void criaUmaPaginaPorTarefaNaColunaDeTitulo() {
        server.expect(requestTo(BASE + "/v1/databases/db1"))
                .andRespond(withSuccess("{\"properties\":{\"Status\":{\"type\":\"select\"},\"Nome\":{\"type\":\"title\"}}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v1/pages")).andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.parent.database_id").value("db1"))
                .andExpect(jsonPath("$.properties.Nome.title[0].text.content").value("Fazer Y"))
                .andExpect(jsonPath("$.children[0].paragraph.rich_text[0].text.content").value("Responsável: Ana"))
                .andRespond(withSuccess("{\"url\":\"https://notion.so/p1\"}", MediaType.APPLICATION_JSON));
        Result r = exporter.export("tok", "db1", payload(Content.TAREFAS));
        assertEquals(1, r.created());
        assertEquals("https://notion.so/p1", r.url());
        server.verify();
    }

    @Test
    void criaUmaPaginaComOResumo() {
        server.expect(requestTo(BASE + "/v1/databases/db1"))
                .andRespond(withSuccess("{\"properties\":{\"Name\":{\"type\":\"title\"}}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v1/pages"))
                .andExpect(jsonPath("$.properties.Name.title[0].text.content").value("Daily"))
                .andExpect(jsonPath("$.children[1].heading_2.rich_text[0].text.content").value("Resumo"))
                .andExpect(jsonPath("$.children[3].bulleted_list_item.rich_text[0].text.content").value("ponto um"))
                .andExpect(jsonPath("$.children[4].heading_3.rich_text[0].text.content").value("Seção"))
                .andRespond(withSuccess("{\"url\":\"https://notion.so/p2\"}", MediaType.APPLICATION_JSON));
        assertEquals("https://notion.so/p2", exporter.export("tok", "db1", payload(Content.RESUMO)).url());
        server.verify();
    }

    @Test
    void tokenRevogadoViraErroDeReconexao() {
        server.expect(requestTo(BASE + "/v1/search")).andRespond(withUnauthorizedRequest());
        var e = assertThrows(IntegrationProviderException.class, () -> exporter.targets("tok"));
        assertEquals(IntegrationProviderException.Kind.AUTH, e.getKind());
    }

    @Test
    void limiteDoServicoViraRateLimit() {
        server.expect(requestTo(BASE + "/v1/search")).andRespond(withTooManyRequests());
        assertEquals(IntegrationProviderException.Kind.RATE_LIMIT,
                assertThrows(IntegrationProviderException.class, () -> exporter.targets("tok")).getKind());
    }
}
