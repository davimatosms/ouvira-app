package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.repository.AdminAlertRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** Deduplicação dos alertas do admin no Postgres real: sobrevive a um serviço novo (como depois de reiniciar). */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class AdminAlertPostgresIT extends PostgresIT {

    @Autowired AdminAlertRepository repo;
    @Autowired EmailSender email;

    @Test
    void mesmaChaveEnviaUmaVezEContinuaSuprimidaDepoisDeReiniciar() {
        Instant t0 = Instant.parse("2026-12-14T12:00:00Z");
        Duration janela = Duration.ofHours(6);
        String chave = "it-dedup-" + System.nanoTime();

        assertTrue(repo.markIfDue(chave, t0, janela));
        assertFalse(repo.markIfDue(chave, t0.plusSeconds(60), janela));

        AdminAlertService depoisDeReiniciar = new AdminAlertService(
                email, Clock.fixed(t0.plus(Duration.ofHours(1)), ZoneOffset.UTC), repo, "", janela);
        assertFalse(depoisDeReiniciar.alert(chave, "s", "b"));

        assertTrue(repo.markIfDue(chave, t0.plus(janela), janela));
    }
}
