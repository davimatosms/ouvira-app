package app.ouvira.api.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** #174: "sair de todos os dispositivos" derruba os tokens antigos; um login novo volta a valer. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
class SessaoHttpPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;

    @Test
    void sairDeTodosDerrubaOsTokensAntigosEOLoginNovoVale() throws Exception {
        AppUser ana = users.save(new AppUser("sessao-ana@exemplo.com"));
        String celular = "Bearer " + jwt.issue(ana);
        String notebook = "Bearer " + jwt.issue(ana);
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, celular)).andExpect(status().isOk());

        mvc.perform(post("/api/me/logout-all").header(HttpHeaders.AUTHORIZATION, celular)).andExpect(status().isNoContent());

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, celular)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, notebook)).andExpect(status().isUnauthorized());

        String novo = "Bearer " + jwt.issue(users.findById(ana.getId()).orElseThrow());
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, novo)).andExpect(status().isOk());
    }

    @Test
    void sairDeTodosNaoMexeNaSessaoDeOutraPessoa() throws Exception {
        String ana = "Bearer " + jwt.issue(users.save(new AppUser("sessao-ana2@exemplo.com")));
        String bia = "Bearer " + jwt.issue(users.save(new AppUser("sessao-bia@exemplo.com")));

        mvc.perform(post("/api/me/logout-all").header(HttpHeaders.AUTHORIZATION, ana)).andExpect(status().isNoContent());

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bia)).andExpect(status().isOk());
    }

    @Test
    void contaExcluidaDerrubaOToken() throws Exception {
        String ana = "Bearer " + jwt.issue(users.save(new AppUser("sessao-ana3@exemplo.com")));
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, ana)).andExpect(status().isOk());

        mvc.perform(delete("/api/me").header(HttpHeaders.AUTHORIZATION, ana)).andExpect(status().isNoContent());

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, ana)).andExpect(status().isUnauthorized());
    }
}
