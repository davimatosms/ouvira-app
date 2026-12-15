package app.ouvira.api.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.InviteRepository;
import app.ouvira.api.service.EmailSender;
import app.ouvira.api.service.JwtService;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Indicação na lista de espera de ponta a ponta: link próprio na confirmação, indicação contada só depois de
 * confirmada, posição na fila (toda inscrição conta, confirmada ou não) e convites na mesma ordem (mais indicações primeiro).
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
@TestPropertySource(properties = "ouvira.admin.emails=davi@x.com")
class WaitlistIndicacaoPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;
    @Autowired InviteRepository invites;
    @Autowired TransactionTemplate tx;
    @MockitoBean EmailSender emailSender;

    @BeforeEach
    void limparLista() {
        jdbc.update("DELETE FROM invite");
        jdbc.update("DELETE FROM waitlist");
    }

    @Test
    void quemIndicaSobeNaFilaEEhConvidadoPrimeiro() throws Exception {
        inscrever("{\"email\":\"caio@w.com\"}");
        inscrever("{\"email\":\"ana@y.com\"}");
        String caio = confirmar("caio@w.com");
        String ana = confirmar("ana@y.com");
        String refAna = JsonPath.read(ana, "$.refCode");
        assertThat(refAna).matches("[a-z2-9]{8}");
        assertThat((Integer) JsonPath.read(caio, "$.position")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(ana, "$.position")).isEqualTo(2);
        assertThat((Integer) JsonPath.read(ana, "$.referrals")).isZero();

        // Bia entra pelo link da Ana; só conta depois que a Bia confirma
        inscrever("{\"email\":\"bia@z.com\",\"ref\":\"" + refAna.toUpperCase() + "\"}");
        assertThat((Integer) JsonPath.read(confirmar("ana@y.com"), "$.referrals")).isZero();
        String bia = confirmar("bia@z.com");
        assertThat((String) JsonPath.read(bia, "$.refCode")).isNotEqualTo(refAna);

        // Repetir a inscrição com o próprio código não muda nada; código estranho é ignorado
        mvc.perform(postar("{\"email\":\"ana@y.com\",\"ref\":\"" + refAna + "\"}")).andExpect(status().isOk());
        inscrever("{\"email\":\"duda@v.com\",\"ref\":\"<script>\"}");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM waitlist WHERE referred_by IS NOT NULL", Integer.class))
                .isEqualTo(1);

        String anaDepois = confirmar("ana@y.com");
        assertThat((Integer) JsonPath.read(anaDepois, "$.referrals")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(anaDepois, "$.position")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(confirmar("caio@w.com"), "$.position")).isEqualTo(2);
        assertThat((Integer) JsonPath.read(confirmar("bia@z.com"), "$.position")).isEqualTo(3);

        // Convites seguem a mesma ordem; a Duda não confirmou, mas a vaga vale desde a inscrição
        List<Long> proximos = tx.execute(s -> invites.lockNextToInvite(5));
        assertThat(proximos).containsExactly(id("ana@y.com"), id("caio@w.com"), id("bia@z.com"), id("duda@v.com"));

        // Quem já foi convidado sai da fila
        jdbc.update("INSERT INTO invite (waitlist_id, email, code_hash, expires_at) VALUES (?, 'ana@y.com', md5(random()::text), now() + interval '14 days')",
                id("ana@y.com"));
        assertThat((Object) JsonPath.read(confirmar("ana@y.com"), "$.position")).isNull();
        assertThat((Integer) JsonPath.read(confirmar("caio@w.com"), "$.position")).isEqualTo(1);

        // O admin vê as indicações de cada inscrição
        String admin = "Bearer " + jwt.issue(users.save(new AppUser("davi@x.com")));
        mvc.perform(get("/api/admin/waitlist").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[?(@.email == 'ana@y.com')].referrals").value(1))
                .andExpect(jsonPath("$.entries[?(@.email == 'caio@w.com')].referrals").value(0));
    }

    private int ip = 0;

    /** Cada inscrição vem de um IP diferente, para não esbarrar no limite por IP de outros testes. */
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postar(String json) {
        int n = ++ip;
        return post("/api/waitlist").contentType(MediaType.APPLICATION_JSON).content(json)
                .with(r -> {
                    r.setRemoteAddr("10.77.0." + n);
                    return r;
                });
    }

    private void inscrever(String json) throws Exception {
        mvc.perform(postar(json)).andExpect(status().isCreated());
        Thread.sleep(5); // created_at diferente para a ordem ser estável
    }

    private String confirmar(String email) throws Exception {
        String token = jdbc.queryForObject("SELECT confirm_token FROM waitlist WHERE email = ?", String.class, email);
        return mvc.perform(get("/api/waitlist/confirm").param("token", token).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private long id(String email) {
        return jdbc.queryForObject("SELECT id FROM waitlist WHERE email = ?", Long.class, email);
    }
}
