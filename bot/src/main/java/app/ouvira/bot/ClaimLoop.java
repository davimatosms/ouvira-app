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
 * Com a API fora do ar, espera o dobro a cada falha seguida, até {@link #MAX_BACKOFF}, e volta ao intervalo normal na
 * primeira resposta; o log avisa na primeira falha, quando o intervalo muda e a cada {@link #LOG_EVERY} falhas.
 */
final class ClaimLoop {

    private static final Logger log = LoggerFactory.getLogger(Main.class);
    /** Teto da espera entre perguntas com a API fora do ar. */
    static final Duration MAX_BACKOFF = Duration.ofSeconds(60);
    /** Com o intervalo já no teto, repete o aviso a cada tantas falhas seguidas. */
    static final int LOG_EVERY = 10;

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
    /** Sinal de vida: chamado quando a API responde ou quando todas as vagas estão ocupadas (#353). */
    private final Runnable heartbeat;
    /** Perguntas seguidas em que a API não respondeu. */
    private int failures;

    ClaimLoop(Callable<Optional<ApiClient.Claim>> source, Consumer<ApiClient.Claim> session, int maxConcurrent,
            Duration every, ExecutorService pool, Sleeper sleeper) {
        this(source, session, maxConcurrent, every, pool, sleeper, () -> {});
    }

    ClaimLoop(Callable<Optional<ApiClient.Claim>> source, Consumer<ApiClient.Claim> session, int maxConcurrent,
            Duration every, ExecutorService pool, Sleeper sleeper, Runnable heartbeat) {
        this.source = source;
        this.session = session;
        this.slots = new Semaphore(maxConcurrent);
        this.every = every;
        this.pool = pool;
        this.sleeper = sleeper;
        this.heartbeat = heartbeat;
    }

    /** Roda até a thread ser interrompida (sai com {@link InterruptedException} na espera). */
    void run() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            if (slots.tryAcquire()) {
                boolean started = false;
                try {
                    var claim = ask();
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
                } catch (RuntimeException e) {
                    log.warn("Não consegui começar a sessão: {}", e.getMessage());
                } finally {
                    if (!started) slots.release();
                }
            } else {
                heartbeat.run();   // vagas cheias: o robô está ocupado gravando, não travado
            }
            sleeper.sleep(nextWait());
        }
    }

    /** Pergunta à API se há reunião. Falha vira "sem reunião" e conta para a espera maior. */
    private Optional<ApiClient.Claim> ask() {
        try {
            Optional<ApiClient.Claim> claim = source.call();
            apiAnswered();
            heartbeat.run();
            return claim;
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();   // a espera logo abaixo encerra o laço
            apiFailed(e);
            return Optional.empty();
        }
    }

    /** Intervalo até a próxima pergunta: o normal, ou o dobro por falha seguida até o teto. */
    Duration nextWait() {
        if (failures == 0) return every;
        Duration cap = every.compareTo(MAX_BACKOFF) > 0 ? every : MAX_BACKOFF;
        Duration d = every.multipliedBy(1L << Math.min(failures, 20));
        return d.compareTo(cap) > 0 ? cap : d;
    }

    private void apiFailed(Exception e) {
        Duration before = nextWait();
        failures++;
        Duration after = nextWait();
        if (failures == 1 || !after.equals(before) || failures % LOG_EVERY == 0) {
            log.warn("Não consegui falar com a API ({} falha(s) seguida(s)): {}. Próxima tentativa em {} s",
                    failures, e.getMessage(), after.toSeconds());
        }
    }

    private void apiAnswered() {
        if (failures > 0) log.info("A API voltou depois de {} falha(s) seguida(s)", failures);
        failures = 0;
    }

    /** Falhas seguidas da API agora (para os testes). */
    int failures() {
        return failures;
    }

    /** Vagas livres agora (para os testes). */
    int freeSlots() {
        return slots.availablePermits();
    }
}
