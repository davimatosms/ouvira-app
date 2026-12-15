package app.ouvira.api.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Boas-vindas na conta (V22, onboarded_at): quem entra pela primeira vez, com nome já preenchido
 * (login com Google), recebe onboarded=false; POST /api/me/onboarding marca e é idempotente.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
class OnboardingHttpPostgresIT extends PostgresIT {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtService jwt;

    @Test
    void contaNovaComNomePassaPelasBoasVindasUmaVezSo() throws Exception {
        AppUser novo = new AppUser("google@exemplo.com");
        novo.setName("Ana do Google");
        String auth = "Bearer " + jwt.issue(users.save(novo));

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana do Google"))
                .andExpect(jsonPath("$.onboarded").value(false));

        mvc.perform(post("/api/me/onboarding").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isNoContent());
        mvc.perform(post("/api/me/onboarding").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isNoContent());

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.onboarded").value(true));
    }

    @Test
    void semLoginNaoMarca() throws Exception {
        mvc.perform(post("/api/me/onboarding")).andExpect(status().isUnauthorized());
    }
}
