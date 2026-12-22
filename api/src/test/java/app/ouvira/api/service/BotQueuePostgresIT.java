package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.BotInternalDtos;
import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.BotSession;
import app.ouvira.api.repository.BotSessionRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Fila do robô no Postgres real: SKIP LOCKED, limite de 2 robôs e a migração V18 batendo com as entidades (ddl-auto=validate). */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class BotQueuePostgresIT extends PostgresIT {

    @Autowired BotSessionRepository sessions;
    @Autowired BotService bots;
    @Autowired PlatformTransactionManager txManager;

    private long novaSessao(long userId, String sala, int segundosParaEntrar) {
        return jdbc.queryForObject("""
                INSERT INTO bot_session (owner_id, platform, meeting_url, meeting_key, title, starts_at, run_at)
                VALUES (?, 'MEET', ?, ?, 'Daily', now() + make_interval(secs => ?::double precision), now() + make_interval(secs => (?::double precision) - 60)) RETURNING id
                """, Long.class, userId, "https://meet.google.com/" + sala, "MEET:" + sala, segundosParaEntrar, segundosParaEntrar);
    }

    @Test
    void sessaoTravadaPorUmWorkerEPuladaPeloOutro() throws Exception {
        long user = novoUsuario("bot@teste.dev");
        novaSessao(user, "aaa-bbbb-ccc", -10);
        novaSessao(user, "ddd-eeee-fff", -5);
        TransactionTemplate tx = new TransactionTemplate(txManager);
        CountDownLatch travou = new CountDownLatch(1);
        CountDownLatch libera = new CountDownLatch(1);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Long> primeiro = pool.submit(() -> tx.execute(s -> {
                Long id = sessions.lockNextDue(OffsetDateTime.now()).orElseThrow().getId();
                travou.countDown();
                try {
                    libera.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return id;
            }));
            assertTrue(travou.await(10, TimeUnit.SECONDS));
            Long segundo = tx.execute(s -> sessions.lockNextDue(OffsetDateTime.now()).map(BotSession::getId).orElse(null));
            libera.countDown();
            assertNotNull(segundo);
            assertNotEquals(primeiro.get(10, TimeUnit.SECONDS), segundo);
        } finally {
            libera.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void soEntregaDuasSessoesEOTerceiroEsperaOuRecebeAviso() {
        long user = novoUsuario("limite@teste.dev");
        novaSessao(user, "aaa-bbbb-ccc", -10);
        // uma pessoa por reunião: aqui o limite é o de robôs, não o saldo de minutos de alguém
        novaSessao(novoUsuario("limite2@teste.dev"), "ddd-eeee-fff", -10);
        novaSessao(novoUsuario("limite3@teste.dev"), "ggg-hhhh-iii", -10);

        Optional<BotInternalDtos.Claim> a = bots.claim();
        Optional<BotInternalDtos.Claim> b = bots.claim();
        Optional<BotInternalDtos.Claim> c = bots.claim();

        assertTrue(a.isPresent());
        assertTrue(b.isPresent());
        assertTrue(c.isEmpty(), "limite de 2 robôs ao mesmo tempo");
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM bot_session WHERE status = 'ENTRANDO'", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM bot_session WHERE status = 'AGENDADO'", Integer.class));
    }

    @Test
    void naoEntregaSessaoQueAindaNaoVenceuNemDeSeguidor() {
        long user = novoUsuario("futuro@teste.dev");
        novaSessao(user, "aaa-bbbb-ccc", 600);
        long host = novaSessao(user, "ddd-eeee-fff", -10);
        long seguidor = novaSessao(user, "ddd-eeee-fff", -10);
        jdbc.update("UPDATE bot_session SET host_session_id = ? WHERE id = ?", host, seguidor);

        assertEquals(host, bots.claim().orElseThrow().sessionId());
        assertTrue(bots.claim().isEmpty());
    }
}
