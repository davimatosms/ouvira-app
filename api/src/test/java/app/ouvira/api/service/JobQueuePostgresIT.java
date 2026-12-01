package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.it.PostgresIT;
import app.ouvira.api.model.Job;
import app.ouvira.api.repository.JobQueueRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** A fila com {@code FOR UPDATE SKIP LOCKED} no Postgres real: cada job vai para um único consumidor. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class JobQueuePostgresIT extends PostgresIT {

    @Autowired JobQueueRepository jobs;
    @Autowired JobWorker worker;
    @Autowired PlatformTransactionManager txManager;

    @Test
    void jobTravadoPorUmaTransacaoEPuladoPelaOutra() throws Exception {
        long user = novoUsuario("fila@teste.dev");
        novaReuniaoNaFila(user, "a.mp3");
        novaReuniaoNaFila(user, "b.mp3");
        TransactionTemplate tx = new TransactionTemplate(txManager);
        CountDownLatch travou = new CountDownLatch(1);
        CountDownLatch libera = new CountDownLatch(1);

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Long> primeiro = pool.submit(() -> tx.execute(s -> {
                Long id = jobs.lockNext().orElseThrow().getId();
                travou.countDown();
                await(libera);          // segura o lock até o segundo consumidor olhar a fila
                return id;
            }));
            assertTrue(travou.await(10, TimeUnit.SECONDS));

            // Sem SKIP LOCKED este SELECT ficaria bloqueado esperando o primeiro.
            Long segundo = tx.execute(s -> jobs.lockNext().map(Job::getId).orElse(null));
            libera.countDown();
            Long idPrimeiro = primeiro.get(10, TimeUnit.SECONDS);

            assertNotNull(segundo);
            assertNotEquals(idPrimeiro, segundo, "o job travado não pode ser entregue de novo");
        } finally {
            libera.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void consumidoresConcorrentesNuncaPegamOMesmoJob() throws Exception {
        long user = novoUsuario("concorrencia@teste.dev");
        int total = 40;
        for (int i = 0; i < total; i++) novaReuniaoNaFila(user, "audio-" + i + ".mp3");

        int consumidores = 8;
        Map<Long, AtomicInteger> entregas = new ConcurrentHashMap<>();
        Set<Long> porThread = ConcurrentHashMap.newKeySet();
        CyclicBarrier largada = new CyclicBarrier(consumidores);
        ExecutorService pool = Executors.newFixedThreadPool(consumidores);
        try {
            List<Future<Integer>> resultados = new ArrayList<>();
            for (int c = 0; c < consumidores; c++) {
                resultados.add(pool.submit(() -> {
                    largada.await(10, TimeUnit.SECONDS);
                    int pegos = 0;
                    while (true) {
                        // o mesmo claim() do worker: SKIP LOCKED + PROCESSING + tentativa, numa transação curta
                        Optional<Job> job = worker.claim();
                        if (job.isEmpty()) return pegos;
                        entregas.computeIfAbsent(job.get().getId(), k -> new AtomicInteger()).incrementAndGet();
                        porThread.add(Thread.currentThread().threadId());
                        pegos++;
                    }
                }));
            }
            int soma = 0;
            for (Future<Integer> f : resultados) soma += f.get(60, TimeUnit.SECONDS);

            assertEquals(total, soma, "todos os jobs foram entregues");
            assertEquals(total, entregas.size());
            entregas.forEach((id, n) -> assertEquals(1, n.get(), "job " + id + " entregue " + n.get() + " vezes"));
            assertTrue(porThread.size() > 1, "mais de um consumidor trabalhou");
        } finally {
            pool.shutdownNow();
        }

        assertEquals(total, jdbc.queryForObject(
                "SELECT count(*) FROM job WHERE status = 'PROCESSING' AND attempts = 1", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM job WHERE status = 'QUEUED'", Integer.class));
    }

    @Test
    void jobComRunAfterNoFuturoNaoESaiDaFila() {
        long user = novoUsuario("adiado@teste.dev");
        long meeting = novaReuniaoNaFila(user, "depois.mp3");
        jdbc.update("UPDATE job SET run_after = now() + interval '1 hour' WHERE meeting_id = ?", meeting);

        assertTrue(worker.claim().isEmpty());
    }

    @Test
    void jobTravadoHaMuitoTempoVoltaParaAFila() {
        long user = novoUsuario("travado@teste.dev");
        long meeting = novaReuniaoNaFila(user, "travado.mp3");
        jdbc.update("UPDATE job SET status = 'PROCESSING', attempts = 1, locked_at = now() - interval '2 hours' "
                + "WHERE meeting_id = ?", meeting);

        worker.recoverStuck();

        assertEquals("QUEUED", jdbc.queryForObject(
                "SELECT status FROM job WHERE meeting_id = ?", String.class, meeting));
        assertNull(jdbc.queryForObject("SELECT locked_at FROM job WHERE meeting_id = ?", Object.class, meeting));
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("tempo esgotado");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
