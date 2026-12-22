package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.provider.GoogleIdentity;
import app.ouvira.api.provider.GoogleTokenVerifier;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.service.EmailSender;
import app.ouvira.api.service.GroqQuotaService;
import app.ouvira.api.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Beta fechado no Postgres real: convites da lista de espera (ordem, sem reconvidar, SKIP LOCKED),
 * cadastro só com convite, consumo único, reenviar/revogar, feedback e alerta de cota da Groq.
 * O {@link EmailSender} é simulado para capturar os códigos de convite e de login.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "ouvira.beta.invite-only=true",
        "ouvira.admin.emails=admin@ouvira.app",
        "ouvira.admin.alert-email=alertas@ouvira.app",
        "ouvira.auth.turnstile-secret=",
        "ouvira.app-url=https://app.ouvira.test"
})
class BetaFechadoPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;
    @Autowired GroqQuotaService quota;
    @Autowired app.ouvira.api.service.FeedbackService feedback;
    @Autowired app.ouvira.api.service.WeeklyDigestService digest;
    @Autowired app.ouvira.api.service.LiveMeetingService live;
    @MockitoBean EmailSender email;
    @MockitoBean GoogleTokenVerifier google;

    String admin;

    @BeforeEach
    void setUp() {
        jdbc.execute("TRUNCATE waitlist, invite RESTART IDENTITY CASCADE");
        admin = "Bearer " + jwt.issue(users.save(new AppUser("admin@ouvira.app")));
    }

    private void naLista(String email, boolean confirmado, String quando) {
        jdbc.update("INSERT INTO waitlist (email, confirm_token, created_at, confirmed_at) VALUES (?, ?, ?::timestamptz, "
                + (confirmado ? "now()" : "NULL") + ")", email, "tok-" + email, quando);
    }

    private JsonNode body(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String codigoDoConvite(String to) {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(email, atLeastOnce()).sendInvite(eq(to), code.capture(), any(), any());
        return code.getValue();
    }

    private ResultActions start(String to, String invite) throws Exception {
        String inv = invite == null ? "" : ",\"inviteCode\":\"" + invite + "\"";
        return mvc.perform(post("/api/auth/email/start").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + to + "\",\"turnstileToken\":\"\"" + inv + "}"));
    }

    /** start + verify com o código de login capturado do e-mail. */
    private ResultActions entrar(String to, String invite) throws Exception {
        start(to, invite).andExpect(status().isNoContent());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(email, atLeastOnce()).sendLoginCode(eq(to), code.capture());
        String inv = invite == null ? "" : ",\"inviteCode\":\"" + invite + "\"";
        return mvc.perform(post("/api/auth/email/verify").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + to + "\",\"code\":\"" + code.getValue() + "\"" + inv + "}"));
    }

    @Test
    void convitesPelaOrdemDaListaSemReconvidar() throws Exception {
        naLista("ana@x.com", true, "2026-11-01T10:00:00Z");
        naLista("bia@x.com", false, "2026-11-02T10:00:00Z");   // não confirmou: a vaga vale igual
        naLista("caio@x.com", true, "2026-11-03T10:00:00Z");
        naLista("duda@x.com", true, "2026-11-04T10:00:00Z");
        novoUsuario("duda@x.com");                              // já tem conta: fica de fora

        mvc.perform(get("/api/admin/invites/queue").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waiting").value(3));

        JsonNode r = body(mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":5}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Request-Id")));

        assertEquals(3, r.get("invited").size());
        assertEquals("ana@x.com", r.get("invited").get(0).get("email").asText());
        assertEquals("bia@x.com", r.get("invited").get(1).get("email").asText());
        assertEquals("caio@x.com", r.get("invited").get(2).get("email").asText());
        assertEquals("PENDING", r.get("invited").get(0).get("status").asText());
        assertTrue(r.get("invited").get(0).get("link").asText().startsWith("https://app.ouvira.test/entrar?convite="));
        assertFalse(r.get("invited").get(0).get("sentAt").isNull());

        // só o hash vai para o banco
        String code = codigoDoConvite("ana@x.com");
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM invite WHERE code_hash LIKE ?", Integer.class,
                "%" + code.replace("-", "") + "%"));

        // de novo: ninguém mais para convidar
        mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invited.length()").value(0));
        mvc.perform(get("/api/admin/invites/queue").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waiting").value(0));

        mvc.perform(get("/api/admin/invites?status=PENDING").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].link").doesNotExist());
    }

    @Test
    void cadastroSoComConviteEConsumoUnico() throws Exception {
        naLista("ana@x.com", true, "2026-11-01T10:00:00Z");
        naLista("caio@x.com", true, "2026-11-02T10:00:00Z");
        naLista("bia@x.com", true, "2026-11-03T10:00:00Z");
        mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"count\":2}")).andExpect(status().isCreated());
        String codigoAna = codigoDoConvite("ana@x.com");

        // fora da lista e na lista sem convite: mesma resposta (LGPD)
        String foraDaLista = start("zeca@x.com", null).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_REQUIRED"))
                .andReturn().getResponse().getContentAsString();
        String naLista = start("bia@x.com", null).andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertEquals(foraDaLista, naLista);
        // código que não existe
        start("zeca@x.com", "AAAA-BBBB-CCCC-DDDD").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_INVALID"));

        // Ana entra pelo link (código minúsculo e com espaços também vale)
        entrar("ana@x.com", codigoAna.toLowerCase().replace("-", " ")).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("ana@x.com"));
        assertEquals("ana@x.com", jdbc.queryForObject("SELECT used_by_email FROM invite WHERE email = 'ana@x.com'", String.class));

        // o mesmo código não vale de novo
        start("zeca@x.com", codigoAna).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_ALREADY_USED"));

        // Caio entra só com o e-mail convidado (sem código)
        entrar("caio@x.com", null).andExpect(status().isOk());

        // quem já tem conta continua entrando sem convite
        novoUsuario("antiga@x.com");
        entrar("antiga@x.com", null).andExpect(status().isOk());
    }

    @Test
    void reenviarRevogarEExpirar() throws Exception {
        naLista("ana@x.com", true, "2026-11-01T10:00:00Z");
        naLista("caio@x.com", true, "2026-11-02T10:00:00Z");
        mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"count\":2}")).andExpect(status().isCreated());
        long idAna = jdbc.queryForObject("SELECT id FROM invite WHERE email = 'ana@x.com'", Long.class);
        long idCaio = jdbc.queryForObject("SELECT id FROM invite WHERE email = 'caio@x.com'", Long.class);
        String antigo = codigoDoConvite("ana@x.com");

        // expira e reenvia: código novo, o antigo deixa de valer
        jdbc.update("UPDATE invite SET expires_at = now() - interval '1 minute' WHERE id = ?", idAna);
        start("ana@x.com", antigo).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVITE_EXPIRED"));
        // sem o código, convite expirado não se distingue de quem não foi convidado
        start("ana@x.com", null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVITE_REQUIRED"));
        JsonNode reenviado = body(mvc.perform(post("/api/admin/invites/" + idAna + "/resend")
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING")));
        String novo = reenviado.get("link").asText().replaceAll(".*convite=", "");
        assertNotEquals(antigo, novo);
        start("zeca@x.com", antigo).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVITE_INVALID"));
        entrar("ana@x.com", novo).andExpect(status().isOk());
        mvc.perform(post("/api/admin/invites/" + idAna + "/resend").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isConflict());

        // revogado não entra e não pode ser reenviado
        mvc.perform(post("/api/admin/invites/" + idCaio + "/revoke").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVOKED"));
        start("caio@x.com", null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVITE_REQUIRED"));
        mvc.perform(post("/api/admin/invites/" + idCaio + "/resend").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/invites/999999/revoke").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void conviteSoValeParaOEmailConvidado() throws Exception {
        naLista("ana@x.com", true, "2026-11-01T10:00:00Z");
        mvc.perform(post("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"count\":1}")).andExpect(status().isCreated());
        String codigo = codigoDoConvite("ana@x.com");

        // login por e-mail com outro e-mail: 403 antes de mandar o código, sem mostrar o e-mail convidado
        String corpo = start("zeca@x.com", codigo).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_EMAIL_MISMATCH"))
                .andExpect(jsonPath("$.message").value(
                        "Este convite foi enviado para outro e-mail. Entre com o e-mail que recebeu o convite."))
                .andReturn().getResponse().getContentAsString();
        assertFalse(corpo.contains("ana"));
        verify(email, never()).sendLoginCode(eq("zeca@x.com"), any());

        // Google com outro e-mail: 403, sem criar conta
        when(google.verify("tok-zeca")).thenReturn(new GoogleIdentity("sub-zeca", "zeca@x.com", true, "Zeca", null));
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"tok-zeca\",\"inviteCode\":\"" + codigo + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_EMAIL_MISMATCH"));
        assertTrue(users.findByEmail("zeca@x.com").isEmpty());

        // o convite segue pendente
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM invite WHERE used_at IS NOT NULL", Integer.class));

        // Google com o e-mail convidado (maiúsculas não importam) entra e consome
        when(google.verify("tok-ana")).thenReturn(new GoogleIdentity("sub-ana", "Ana@X.com", true, "Ana", null));
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"tok-ana\",\"inviteCode\":\"" + codigo + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("ana@x.com"));
        assertEquals("ana@x.com", jdbc.queryForObject("SELECT used_by_email FROM invite WHERE email = 'ana@x.com'", String.class));
    }

    @Test
    void naoAdminNaoAcessaAdmin() throws Exception {
        String comum = "Bearer " + jwt.issue(users.save(new AppUser("comum@x.com")));
        mvc.perform(get("/api/admin/invites").header(HttpHeaders.AUTHORIZATION, comum)).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/feedback")).andExpect(status().isUnauthorized());
    }

    @Test
    void feedbackComReuniaoDoUsuarioEListagemDoAdmin() throws Exception {
        AppUser ana = users.save(new AppUser("ana@x.com"));
        long outra = novoUsuario("outra@x.com");
        String minhaReuniao = jdbc.queryForObject("INSERT INTO meeting (owner_id, title) VALUES (?, 'Minha') RETURNING public_id::text", String.class, ana.getId());
        String reuniaoAlheia = jdbc.queryForObject("INSERT INTO meeting (owner_id, title) VALUES (?, 'Alheia') RETURNING public_id::text", String.class, outra);
        String bearer = "Bearer " + jwt.issue(ana);

        mvc.perform(post("/api/feedback").header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Resumo ótimo\",\"rating\":5,\"meetingId\":\"" + minhaReuniao + "\",\"context\":\"meeting\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meetingId").value(minhaReuniao))
                .andExpect(jsonPath("$.createdAt").exists());
        mvc.perform(post("/api/feedback").header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"x\",\"meetingId\":\"" + reuniaoAlheia + "\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/feedback").header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Sem reunião\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/admin/feedback").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].text").value("Sem reunião"))
                .andExpect(jsonPath("$[1].userEmail").value("ana@x.com"))
                .andExpect(jsonPath("$[1].rating").value(5));

        // a pergunta não abre sozinha para quem já mandou feedback
        mvc.perform(post("/api/feedback/prompt").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.show").value(false));
        // para os outros, só na primeira vez
        AppUser nova = users.save(new AppUser("nova@x.com"));
        String novaBearer = "Bearer " + jwt.issue(nova);
        for (boolean show : new boolean[] {true, false}) {
            mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, novaBearer))
                    .andExpect(jsonPath("$.feedbackPrompt").value(show));
            mvc.perform(post("/api/feedback/prompt").header(HttpHeaders.AUTHORIZATION, novaBearer))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.show").value(show));
        }
        // só a nota basta; nada não vale, nem direto no banco
        mvc.perform(post("/api/feedback").header(HttpHeaders.AUTHORIZATION, novaBearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":3,\"context\":\"/app/agenda/\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.text").doesNotExist());
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO feedback (user_id) VALUES (?)", nova.getId()));
        jdbc.update("DELETE FROM app_user WHERE id = ?", nova.getId());

        // apagar a reunião mantém o feedback, sem o vínculo
        jdbc.update("DELETE FROM meeting WHERE public_id = ?::uuid", minhaReuniao);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM feedback WHERE meeting_id IS NULL AND rating = 5", Integer.class));
        // apagar a conta (LGPD) apaga o feedback
        jdbc.update("DELETE FROM app_user WHERE id = ?", ana.getId());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM feedback", Integer.class));
    }

    @Test
    void salvarAPessoaNaoReabreAPerguntaDeFeedback() {
        long id = users.save(new AppUser("semanal@x.com")).getId();
        jdbc.update("INSERT INTO meeting (owner_id, title, status) VALUES (?, 'Pronta', 'DONE')", id);
        // a pergunta abre enquanto o resumo da semana está sendo enviado: ele leu a pessoa antes e salva depois
        doAnswer(i -> {
            assertTrue(feedback.claimPrompt(id).show());
            return null;
        }).when(email).sendWeeklyDigest(eq("semanal@x.com"), any());
        digest.sendAll();
        verify(email).sendWeeklyDigest(eq("semanal@x.com"), any());
        assertNotNull(jdbc.queryForObject("SELECT weekly_sent_at FROM app_user WHERE id = ?", java.sql.Timestamp.class, id));
        assertFalse(feedback.claimPrompt(id).show());
        jdbc.update("DELETE FROM app_user WHERE id = ?", id);
    }

    @Test
    void perguntaDeFeedbackEsperaAGravacaoTerminar() {
        long id = users.save(new AppUser("gravando@x.com")).getId();
        // plano Grátis: a extensão ouve 402 e continua gravando, sem reunião ao vivo
        assertThrows(app.ouvira.api.exception.PaymentRequiredException.class, () -> live.start(id, "Reunião"));
        assertFalse(feedback.claimPrompt(id).show());
        // a gravação chegou, mas há outra ao vivo e depois um robô na sala
        jdbc.update("INSERT INTO meeting (owner_id, title, source, status) VALUES (?, 'Pronta', 'extension', 'LIVE')", id);
        assertFalse(feedback.claimPrompt(id).show());
        jdbc.update("UPDATE meeting SET status = 'DONE' WHERE owner_id = ?", id);
        jdbc.update("INSERT INTO bot_session (owner_id, platform, meeting_url, meeting_key, starts_at, run_at, status)"
                + " VALUES (?, 'MEET', 'https://meet.google.com/x', 'meet:x', now(), now(), 'GRAVANDO')", id);
        assertFalse(feedback.claimPrompt(id).show());
        jdbc.update("UPDATE bot_session SET status = 'CONCLUIDO' WHERE owner_id = ?", id);
        // nada disso gastou a única abertura
        assertTrue(feedback.claimPrompt(id).show());
        jdbc.update("DELETE FROM app_user WHERE id = ?", id);

        // gravação que nunca chegou não bloqueia para sempre
        long outra = users.save(new AppUser("descartou@x.com")).getId();
        jdbc.update("UPDATE app_user SET extension_recording_at = now() - interval '13 hours' WHERE id = ?", outra);
        assertTrue(feedback.claimPrompt(outra).show());
        jdbc.update("DELETE FROM app_user WHERE id = ?", outra);
    }

    @Test
    void alertaDeCotaDaGroqSaiUmaVezSo() {
        quota.recordAudio(24000, new HttpHeaders());   // 83% de 28.800 s do dia
        quota.recordAudio(1000, new HttpHeaders());    // continua acima: não repete
        verify(email, times(1)).sendAdminAlert(eq("alertas@ouvira.app"), contains("Cota diária da Groq"), any());
    }
}
