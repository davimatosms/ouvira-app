package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.service.JwtService;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Isolamento entre usuários (#156): logada como B, nenhuma rota com id deixa ler, mudar ou apagar
 * o que é de A. Cada chamada com o id de A deve dar 404 (nem 2xx, nem 403, que confirmaria que o
 * recurso existe), e nenhuma tabela muda. As listas de B não podem trazer nada de A.
 *
 * <p>Uma rota nova com id em {@code /api/**} faz o teste falhar até ganhar um caso aqui (ou entrar
 * em {@link #FORA}, com o motivo).
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
class IsolamentoEntreUsuariosPostgresIT extends PostgresIT {

    /** Rotas com variável que não recebem id de recurso de outra pessoa. */
    static final Set<String> FORA = Set.of(
            "/api/admin/invites/{id}/resend",        // só admin
            "/api/admin/invites/{id}/revoke",        // só admin
            "/api/internal/bot/sessions/{id}/audio", // token do robô, não de usuário
            "/api/internal/bot/sessions/{id}/opt-out",
            "/api/internal/bot/sessions/{id}/status",
            "/api/internal/bot/sessions/{id}/participants",
            "/api/internal/bot/sessions/{id}/speakers",
            "/api/public/share/{token}",             // link público por desenho
            "/api/public/transcricao/{token}",       // transcrição para quem participou (#317), por desenho
            "/api/calendar/{tipo}",                  // {tipo} = google/microsoft da própria pessoa
            "/api/calendar/{tipo}/callback",
            "/api/calendar/{tipo}/connect",
            "/api/integrations/{tipo}",
            "/api/integrations/{tipo}/callback",
            "/api/integrations/{tipo}/connect",
            "/api/integrations/{tipo}/targets",
            "/api/integrations/{tipo}/token");

    static final String SEGREDO = "SEGREDO-DA-ANA";

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    record Caso(HttpMethod method, String rota, String url, String body) {}

    @Test
    void outraPessoaNaoLeNemMudaNadaDaAna() throws Exception {
        long ana = novoUsuario("ana@x.com");
        long bia = novoUsuario("bia@x.com");
        String biaToken = "Bearer " + jwt.issue(users.findById(bia).orElseThrow());

        // --- tudo da Ana ---
        long reuniao = novaReuniaoNaFila(ana, "ana.wav");
        jdbc.update("UPDATE meeting SET title = ?, status = 'DONE' WHERE id = ?", SEGREDO, reuniao);
        jdbc.update("UPDATE job SET status = 'DONE' WHERE meeting_id = ?", reuniao);
        jdbc.update("INSERT INTO summary (meeting_id, summary_md) VALUES (?, ?)", reuniao, SEGREDO);
        long tarefa = id("INSERT INTO task (meeting_id, description) VALUES (?, ?) RETURNING id", reuniao, SEGREDO);
        long equipe = id("INSERT INTO team (name, owner_id) VALUES (?, ?) RETURNING id", SEGREDO, ana);
        jdbc.update("INSERT INTO team_member (team_id, user_id, role) VALUES (?, ?, 'dono')", equipe, ana);
        long convite = id("INSERT INTO team_invite (team_id, email, invited_by) VALUES (?, 'carla@x.com', ?) RETURNING id", equipe, ana);
        jdbc.update("INSERT INTO meeting_team (meeting_id, team_id, shared_by) VALUES (?, ?, ?)", reuniao, equipe, ana);
        jdbc.update("INSERT INTO share_link (meeting_id, token) VALUES (?, 'tok-ana')", reuniao);
        long webhook = id("INSERT INTO webhook_endpoint (owner_id, url, secret_enc, events) VALUES (?, 'https://ana.example/hook', 'x', 'meeting.done') RETURNING id", ana);
        long entrega = id("INSERT INTO webhook_delivery (endpoint_id, event, payload_json, status) VALUES (?, 'meeting.done', '{}', 'FAILED') RETURNING id", webhook);
        long mcp = id("INSERT INTO mcp_token (owner_id, name, token_hash, prefix) VALUES (?, ?, 'hash-ana', 'ovr_ana') RETURNING id", ana, SEGREDO);
        long pergunta = id("INSERT INTO ask_history (user_id, question, answer) VALUES (?, ?, ?) RETURNING id", ana, SEGREDO, SEGREDO);
        long robo = id("INSERT INTO bot_session (owner_id, platform, meeting_url, meeting_key, starts_at, run_at)"
                + " VALUES (?, 'meet', 'https://meet.google.com/abc-defg-hij', 'abc-defg-hij', now() + interval '1 day', now() + interval '1 day') RETURNING id", ana);
        long agenda = id("INSERT INTO calendar_connection (owner_id, provider, access_token_enc) VALUES (?, 'google', 'x') RETURNING id", ana);
        long evento = id("INSERT INTO calendar_event (owner_id, connection_id, external_id, title, starts_at, ends_at, meeting_url, platform, series_key)"
                + " VALUES (?, ?, 'ev-ana', ?, now() + interval '1 day', now() + interval '1 day 1 hour', 'https://meet.google.com/abc-defg-hij', 'meet', 'serie-ana') RETURNING id",
                ana, agenda, SEGREDO);

        // --- o que é da Bia (para os casos que misturam as duas) ---
        long reuniaoBia = novaReuniaoNaFila(bia, "bia.wav");
        long equipeBia = id("INSERT INTO team (name, owner_id) VALUES ('Equipe da Bia', ?) RETURNING id", bia);
        jdbc.update("INSERT INTO team_member (team_id, user_id, role) VALUES (?, ?, 'dono')", equipeBia, bia);

        List<Caso> casos = List.of(
                caso("GET", "/api/meetings/{id}", "/api/meetings/" + reuniao, null),
                caso("PATCH", "/api/meetings/{id}", "/api/meetings/" + reuniao, "{\"title\":\"invadido\"}"),
                caso("DELETE", "/api/meetings/{id}", "/api/meetings/" + reuniao, null),
                caso("GET", "/api/meetings/{id}/audio", "/api/meetings/" + reuniao + "/audio", null),
                caso("DELETE", "/api/meetings/{id}/audio", "/api/meetings/" + reuniao + "/audio", null),
                caso("GET", "/api/meetings/{id}/events", "/api/meetings/" + reuniao + "/events", null),
                caso("POST", "/api/meetings/{id}/reprocess", "/api/meetings/" + reuniao + "/reprocess", null),
                caso("POST", "/api/meetings/{id}/summary/retry", "/api/meetings/" + reuniao + "/summary/retry", null),
                caso("GET", "/api/meetings/{id}/summary/retry", "/api/meetings/" + reuniao + "/summary/retry", null),
                caso("POST", "/api/meetings/{id}/tasks", "/api/meetings/" + reuniao + "/tasks", "{\"text\":\"invadido\"}"),
                caso("GET", "/api/meetings/{id}/coach", "/api/meetings/" + reuniao + "/coach", null),
                caso("GET", "/api/meetings/{id}/engajamento", "/api/meetings/" + reuniao + "/engajamento", null),
                caso("GET", "/api/meetings/{id}/exports", "/api/meetings/" + reuniao + "/exports", null),
                caso("POST", "/api/meetings/{id}/export", "/api/meetings/" + reuniao + "/export",
                        "{\"tipo\":\"slack\",\"targetId\":\"c1\",\"conteudo\":\"resumo\"}"),
                caso("GET", "/api/meetings/{id}/live", "/api/meetings/" + reuniao + "/live", null),
                caso("POST", "/api/meetings/{id}/live/chunks", "/api/meetings/" + reuniao + "/live/chunks", "MULTIPART"),
                caso("POST", "/api/meetings/{id}/live/stop", "/api/meetings/" + reuniao + "/live/stop", null),
                caso("POST", "/api/meetings/{id}/live/ping", "/api/meetings/" + reuniao + "/live/ping", null),
                caso("DELETE", "/api/meetings/{id}/live", "/api/meetings/" + reuniao + "/live", null),
                caso("GET", "/api/meetings/{id}/participant-email", "/api/meetings/" + reuniao + "/participant-email", null),
                caso("POST", "/api/meetings/{id}/participant-email/send", "/api/meetings/" + reuniao + "/participant-email/send",
                        "{\"emails\":[\"carla@x.com\"]}"),
                caso("GET", "/api/meetings/{id}/share", "/api/meetings/" + reuniao + "/share", null),
                caso("POST", "/api/meetings/{id}/share", "/api/meetings/" + reuniao + "/share", "{}"),
                caso("DELETE", "/api/meetings/{id}/share", "/api/meetings/" + reuniao + "/share", null),
                caso("GET", "/api/meetings/{meetingId}/teams", "/api/meetings/" + reuniao + "/teams", null),
                caso("POST", "/api/meetings/{meetingId}/teams/{teamId}", "/api/meetings/" + reuniao + "/teams/" + equipeBia, null),
                caso("POST", "/api/meetings/{meetingId}/teams/{teamId}", "/api/meetings/" + reuniaoBia + "/teams/" + equipe, null),
                caso("DELETE", "/api/meetings/{meetingId}/teams/{teamId}", "/api/meetings/" + reuniao + "/teams/" + equipe, null),
                caso("PATCH", "/api/tasks/{id}", "/api/tasks/" + tarefa, "{\"done\":true}"),
                caso("GET", "/api/teams/{id}", "/api/teams/" + equipe, null),
                caso("PATCH", "/api/teams/{id}", "/api/teams/" + equipe, "{\"name\":\"invadida\"}"),
                caso("DELETE", "/api/teams/{id}", "/api/teams/" + equipe, null),
                caso("GET", "/api/teams/{id}/invites", "/api/teams/" + equipe + "/invites", null),
                caso("POST", "/api/teams/{id}/invites", "/api/teams/" + equipe + "/invites", "{\"email\":\"bia@x.com\"}"),
                caso("DELETE", "/api/teams/{id}/invites/{inviteId}", "/api/teams/" + equipe + "/invites/" + convite, null),
                caso("GET", "/api/teams/{id}/members", "/api/teams/" + equipe + "/members", null),
                caso("DELETE", "/api/teams/{id}/members/{userId}", "/api/teams/" + equipe + "/members/" + ana, null),
                caso("GET", "/api/teams/{id}/meetings", "/api/teams/" + equipe + "/meetings", null),
                caso("POST", "/api/team-invites/{inviteId}/accept", "/api/team-invites/" + convite + "/accept", null),
                caso("POST", "/api/team-invites/{inviteId}/decline", "/api/team-invites/" + convite + "/decline", null),
                caso("DELETE", "/api/ask/history/{id}", "/api/ask/history/" + pergunta, null),
                caso("GET", "/api/bot/sessions/{id}", "/api/bot/sessions/" + robo, null),
                caso("DELETE", "/api/bot/sessions/{id}", "/api/bot/sessions/" + robo, null),
                caso("PATCH", "/api/calendar/events/{id}", "/api/calendar/events/" + evento, "{\"autoJoin\":true}"),
                caso("PUT", "/api/calendar/events/{id}/bot-invite", "/api/calendar/events/" + evento + "/bot-invite", "{\"invited\":true}"),
                caso("PATCH", "/api/calendar/events/{id}/series", "/api/calendar/events/" + evento + "/series", "{\"autoJoin\":true}"),
                caso("DELETE", "/api/mcp/tokens/{id}", "/api/mcp/tokens/" + mcp, null),
                caso("PATCH", "/api/webhooks/{id}", "/api/webhooks/" + webhook, "{\"active\":false}"),
                caso("DELETE", "/api/webhooks/{id}", "/api/webhooks/" + webhook, null),
                caso("GET", "/api/webhooks/{id}/deliveries", "/api/webhooks/" + webhook + "/deliveries", null),
                caso("POST", "/api/webhooks/{id}/deliveries/{deliveryId}/retry",
                        "/api/webhooks/" + webhook + "/deliveries/" + entrega + "/retry", null),
                caso("POST", "/api/webhooks/{id}/test", "/api/webhooks/" + webhook + "/test", null));

        // toda rota com id precisa de pelo menos um caso
        Set<String> cobertas = new TreeSet<>();
        casos.forEach(c -> cobertas.add(c.method() + " " + c.rota()));
        Set<String> semCaso = new TreeSet<>();
        for (String rota : rotasComId()) if (!cobertas.contains(rota) && !FORA.contains(rota.substring(rota.indexOf(' ') + 1))) semCaso.add(rota);
        assertEquals(Set.of(), semCaso, "Rota com id sem caso de isolamento: adicione em IsolamentoEntreUsuariosPostgresIT");

        String antes = retrato();
        List<String> falhas = new ArrayList<>();
        for (Caso c : casos) {
            MvcResult r = mvc.perform(pedido(c).header(HttpHeaders.AUTHORIZATION, biaToken)).andReturn();
            int status = r.getResponse().getStatus();
            String corpo = r.getResponse().getContentAsString();
            if (status != 404) falhas.add(c.method() + " " + c.url() + " -> " + status);
            else if (corpo.contains(SEGREDO)) falhas.add(c.method() + " " + c.url() + " -> 404 com dado da Ana no corpo");
        }
        assertEquals(List.of(), falhas, "Rotas que não devolveram 404 para outra pessoa");
        assertEquals(antes, retrato(), "Uma chamada da Bia mudou dados da Ana");

        // listas da Bia não trazem nada da Ana
        for (String lista : List.of("/api/meetings", "/api/meetings?scope=minhas", "/api/tasks", "/api/tasks?scope=minhas",
                "/api/teams", "/api/me/team-invites", "/api/ask/history", "/api/bot/sessions", "/api/calendar/events",
                "/api/calendar/connections", "/api/webhooks", "/api/mcp")) {
            MvcResult r = mvc.perform(get(lista).header(HttpHeaders.AUTHORIZATION, biaToken)).andReturn();
            String corpo = r.getResponse().getContentAsString();
            assertFalse(corpo.contains(SEGREDO) || corpo.contains("ana.example") || corpo.contains("ovr_ana"),
                    lista + " trouxe dado da Ana: " + corpo);
        }
        String escopoEquipe = mvc.perform(get("/api/meetings").param("scope", "equipe:" + equipe)
                .header(HttpHeaders.AUTHORIZATION, biaToken)).andReturn().getResponse().getContentAsString();
        assertFalse(escopoEquipe.contains(SEGREDO), "scope=equipe da Ana trouxe reunião dela: " + escopoEquipe);
    }

    private Caso caso(String method, String rota, String url, String body) {
        return new Caso(HttpMethod.valueOf(method), rota, url, body);
    }

    private MockHttpServletRequestBuilder pedido(Caso c) {
        if ("MULTIPART".equals(c.body())) {
            return multipart(c.url())
                    .file(new MockMultipartFile("file", "t.webm", "audio/webm", new byte[] {1, 2, 3}))
                    .param("seq", "0");
        }
        MockHttpServletRequestBuilder b = request(c.method(), c.url());
        if (c.body() != null) b = b.contentType(MediaType.APPLICATION_JSON).content(c.body());
        return b;
    }

    /** "MÉTODO /rota" de todo mapeamento em /api/** com variável no caminho. */
    private Set<String> rotasComId() {
        Set<String> out = new TreeSet<>();
        Pattern var = Pattern.compile("\\{[^}]+}");
        mappings.getHandlerMethods().keySet().forEach(info -> {
            for (String path : info.getPatternValues()) {
                Matcher m = var.matcher(path);
                if (!path.startsWith("/api/") || !m.find()) continue;
                var metodos = info.getMethodsCondition().getMethods();
                if (metodos.isEmpty()) out.add("GET " + path);
                metodos.forEach(mt -> out.add(mt.name() + " " + path));
            }
        });
        return out;
    }

    /** Conteúdo das tabelas que uma chamada indevida poderia mudar. */
    private String retrato() {
        StringBuilder sb = new StringBuilder();
        for (String t : List.of("meeting", "job", "summary", "task", "team", "team_member", "team_invite", "meeting_team",
                "share_link", "webhook_endpoint", "webhook_delivery", "mcp_token", "ask_history", "bot_session",
                "calendar_connection", "calendar_event", "meeting_export")) {
            sb.append(t).append('=')
                    .append(jdbc.queryForObject("SELECT coalesce(json_agg(x ORDER BY x::text)::text, '') FROM " + t + " x", String.class))
                    .append('\n');
        }
        return sb.toString();
    }

    private long id(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
