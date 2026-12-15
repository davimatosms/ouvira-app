package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.BotStatus;
import app.ouvira.api.repository.BotSessionRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** As consultas da fila do robô contra um Postgres de verdade, incluindo o {@code SKIP LOCKED}. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class BotSessionPostgresIT extends PostgresIT {

    private static final OffsetDateTime AGORA = OffsetDateTime.of(2026, 12, 15, 13, 0, 0, 0, ZoneOffset.UTC);

    @Autowired BotSessionRepository sessions;
    @Autowired PlatformTransactionManager txManager;

    private long sessao(long dono, String chave, String status, OffsetDateTime inicio, OffsetDateTime runAt,
                        OffsetDateTime atualizadaEm) {
        return jdbc.queryForObject("""
                INSERT INTO bot_session (owner_id, platform, meeting_url, meeting_key, starts_at, run_at, status,
                                         created_at, updated_at)
                VALUES (?, 'MEET', 'https://meet.google.com/abc-defg-hij', ?, ?, ?, ?, ?, ?) RETURNING id
                """, Long.class, dono, chave, inicio, runAt, status, atualizadaEm, atualizadaEm);
    }

    private long agendada(long dono, OffsetDateTime runAt) {
        return sessao(dono, "MEET:abc-defg-hij", "AGENDADO", runAt.plusMinutes(1), runAt, AGORA);
    }

    private Optional<Long> proximaNumaTransacao() {
        return new TransactionTemplate(txManager).execute(s -> sessions.lockNextDue(AGORA).map(BotSession::getId));
    }

    @Test
    void lockNextDuePegaAVencidaMaisAntiga() {
        long ana = novoUsuario("ana@x.com");
        long vencidaNova = agendada(ana, AGORA.minusMinutes(1));
        long vencidaAntiga = agendada(ana, AGORA.minusMinutes(5));
        agendada(ana, AGORA.plusMinutes(10)); // ainda não venceu
        sessao(ana, "MEET:x", "GRAVANDO", AGORA.minusMinutes(20), AGORA.minusMinutes(21), AGORA);
        sessao(ana, "MEET:y", "CONCLUIDO", AGORA.minusHours(2), AGORA.minusHours(2), AGORA);
        long hospedada = agendada(ana, AGORA.minusMinutes(30));
        jdbc.update("UPDATE bot_session SET host_session_id = ? WHERE id = ?", vencidaAntiga, hospedada);

        assertEquals(Optional.of(vencidaAntiga), proximaNumaTransacao());

        jdbc.update("UPDATE bot_session SET status = 'ENTRANDO' WHERE id = ?", vencidaAntiga);
        assertEquals(Optional.of(vencidaNova), proximaNumaTransacao());

        jdbc.update("UPDATE bot_session SET status = 'ENTRANDO' WHERE id = ?", vencidaNova);
        assertEquals(Optional.empty(), proximaNumaTransacao());
    }

    @Test
    void duasTransacoesNaoPegamAMesmaSessao() {
        long ana = novoUsuario("ana@x.com");
        long primeira = agendada(ana, AGORA.minusMinutes(5));
        long segunda = agendada(ana, AGORA.minusMinutes(1));

        long[] daOutra = new long[1];
        Long travada = new TransactionTemplate(txManager).execute(s -> {
            long minha = sessions.lockNextDue(AGORA).orElseThrow().getId();
            // A outra transação roda em outra thread enquanto esta ainda segura a trava.
            daOutra[0] = CompletableFuture.supplyAsync(this::proximaNumaTransacao).join().orElseThrow();
            return minha;
        });

        assertEquals(primeira, travada);
        assertEquals(segunda, daOutra[0]);
    }

    @Test
    void findHostCandidatesSoAMesmaSalaAbertaNaJanela() {
        long ana = novoUsuario("ana@x.com");
        long bia = novoUsuario("bia@x.com");
        String sala = "MEET:abc-defg-hij";
        long daAna = sessao(ana, sala, "AGENDADO", AGORA, AGORA.minusMinutes(1), AGORA);
        long daBia = sessao(bia, sala, "GRAVANDO", AGORA.plusMinutes(5), AGORA.plusMinutes(4), AGORA);
        sessao(bia, sala, "CONCLUIDO", AGORA, AGORA.minusMinutes(1), AGORA);              // já fechou
        sessao(bia, sala, "AGENDADO", AGORA.plusHours(2), AGORA.plusHours(2), AGORA);    // fora da janela
        sessao(bia, "MEET:outra-sala", "AGENDADO", AGORA, AGORA.minusMinutes(1), AGORA); // outra sala
        long hospedada = sessao(bia, sala, "AGENDADO", AGORA, AGORA.minusMinutes(1), AGORA);
        jdbc.update("UPDATE bot_session SET host_session_id = ? WHERE id = ?", daAna, hospedada);

        List<Long> ids = sessions.findHostCandidates(sala, BotStatus.OPEN, AGORA.minusMinutes(30), AGORA.plusMinutes(30))
                .stream().map(BotSession::getId).toList();

        assertEquals(List.of(daAna, daBia), ids);
    }

    @Test
    void findStaleSoAsAtivasParadasHaMaisQueOCorte() {
        long ana = novoUsuario("ana@x.com");
        OffsetDateTime corte = AGORA.minusMinutes(10);
        long parada = sessao(ana, "MEET:a", "GRAVANDO", AGORA.minusHours(1), AGORA.minusHours(1), AGORA.minusMinutes(30));
        sessao(ana, "MEET:b", "GRAVANDO", AGORA.minusHours(1), AGORA.minusHours(1), AGORA.minusMinutes(2)); // viva
        sessao(ana, "MEET:c", "CONCLUIDO", AGORA.minusHours(1), AGORA.minusHours(1), AGORA.minusMinutes(30));
        long hospedada = sessao(ana, "MEET:a", "GRAVANDO", AGORA.minusHours(1), AGORA.minusHours(1), AGORA.minusMinutes(30));
        jdbc.update("UPDATE bot_session SET host_session_id = ? WHERE id = ?", parada, hospedada);

        List<Long> ids = sessions.findStale(BotStatus.ACTIVE, corte).stream().map(BotSession::getId).toList();

        assertEquals(List.of(parada), ids);
    }
}
