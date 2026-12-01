package app.ouvira.api.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * O health do deploy depende só da app e do Postgres. Aqui o SMTP está vazio ({@code spring.mail.host=}),
 * como num deploy sem e-mail configurado, e mesmo assim tudo precisa estar UP.
 */
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class HealthIT extends PostgresIT {

    @Autowired MockMvc mvc;

    @Test
    void healthFicaUpSemSmtp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void livenessEReadinessFicamUpSemLogin() throws Exception {
        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
