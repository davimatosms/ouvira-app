package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.service.CleanupJob;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** A limpeza diária apaga só códigos e convites recusados antigos; a lista de espera fica intacta. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class CleanupPostgresIT extends PostgresIT {

    @Autowired CleanupJob cleanup;

    private void codigo(String email, String expira) {
        jdbc.update("INSERT INTO login_code (email, code_hash, expires_at) VALUES (?, 'h', now() + ?::interval)", email, expira);
    }

    private void convite(long team, long dono, String email, String status, String respondido) {
        jdbc.update("INSERT INTO team_invite (team_id, email, invited_by, status, responded_at) VALUES (?, ?, ?, ?, now() + ?::interval)",
                team, email, dono, status, respondido);
    }

    @Test
    void apagaSoOQueVenceu() {
        jdbc.update("DELETE FROM login_code");
        jdbc.update("DELETE FROM waitlist WHERE email = 'lista@x.com'");
        codigo("velho@x.com", "-2 days");
        codigo("ontem@x.com", "-2 hours");
        codigo("novo@x.com", "10 minutes");
        long dono = novoUsuario("dono@x.com");
        long team = jdbc.queryForObject("INSERT INTO team (name, owner_id) VALUES ('T', ?) RETURNING id", Long.class, dono);
        convite(team, dono, "recusou-faz-tempo@x.com", "recusado", "-40 days");
        convite(team, dono, "recusou-agora@x.com", "recusado", "-2 days");
        convite(team, dono, "aceitou@x.com", "aceito", "-40 days");
        jdbc.update("INSERT INTO team_invite (team_id, email, invited_by) VALUES (?, 'pendente@x.com', ?)", team, dono);
        jdbc.update("INSERT INTO waitlist (email, confirm_token) VALUES ('lista@x.com', 'tok-limpeza')");

        cleanup.run();

        assertEquals(List.of("novo@x.com", "ontem@x.com"),
                jdbc.queryForList("SELECT email FROM login_code ORDER BY email", String.class));
        assertEquals(List.of("aceitou@x.com", "pendente@x.com", "recusou-agora@x.com"),
                jdbc.queryForList("SELECT email FROM team_invite ORDER BY email", String.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM waitlist WHERE email = 'lista@x.com'", Integer.class));
    }
}
