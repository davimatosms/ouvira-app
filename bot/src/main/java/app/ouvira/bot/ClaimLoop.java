package app.ouvira.bot;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * O laço que pergunta à API se há reunião para entrar. Segura o limite de robôs ao mesmo tempo com um
 * {@link Semaphore}: a vaga só fica ocupada enquanto a sessão roda, e volta quando a API não responde, quando
 * não há reunião ou quando a sessão cai. Sem vaga livre, não pergunta à API e só espera o próximo intervalo.
 */
final class ClaimLoop {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    /** Espera o intervalo entre perguntas; nos testes, não espera o tempo real. */
    @FunctionalInterface
    interface Sleeper {
        void sleep(Duration d) throws InterruptedException;
    }

    private final Callable<Optional<ApiClient.Claim>> source;
    private final Consumer<ApiClient.Claim> session;
    private final Semaphore slots;
    private final Duration every;
    private final ExecutorService pool;
    private final Sleeper sleeper;

    ClaimLoop(Callable<Optional<ApiClient.Claim>> source, Consumer<ApiClient.Claim> session, int maxConcurrent,
            Duration every, ExecutorService pool, Sleeper sleeper) {
        this.source = source;
        this.session = session;
        this.slots = new Semaphore(maxConcurrent);
        this.every = every;
        this.pool = pool;
        this.sleeper = sleeper;
    }

    /** Roda até a thread ser interrompida (sai com {@link InterruptedException} na espera). */
    void run() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            if (slots.tryAcquire()) {
                boolean started = false;
                try {
                    var claim = source.call();
                    if (claim.isPresent()) {
                        started = true;
                        pool.submit(() -> {
                            try {
                                session.accept(claim.get());
                            } catch (RuntimeException e) {
                                log.error("Sessão {} caiu", claim.get().sessionId(), e);
                            } finally {
                                slots.release();
                            }
                        });
                    }
                } catch (Exception e) {
                    log.warn("Não consegui falar com a API: {}", e.getMessage());
                } finally {
                    if (!started) slots.release();
                }
            }
            sleeper.sleep(every);
        }
    }

    /** Vagas livres agora (para os testes). */
    int freeSlots() {
        return slots.availablePermits();
    }
}
