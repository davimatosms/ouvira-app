package app.ouvira.bot;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ouvira Notetaker. Pergunta à API, de tempos em tempos, se há reunião para entrar ({@code POST /claim}); a API
 * é quem decide a ordem e o limite de robôs ao mesmo tempo. Cada sessão roda numa thread própria, com o seu
 * Chromium, o seu sink de áudio e o seu ffmpeg.
 */
public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private Main() {}

    public static void main(String[] args) throws Exception {
        BotConfig config = BotConfig.fromEnv(System.getenv());
        ApiClient api = new ApiClient(config.apiUrl(), config.apiToken());
        BotRunner runner = new BotRunner(config, api);
        Semaphore slots = new Semaphore(config.maxConcurrent());
        ExecutorService pool = Executors.newFixedThreadPool(config.maxConcurrent());
        Runtime.getRuntime().addShutdownHook(new Thread(pool::shutdownNow));
        log.info("Ouvira Notetaker no ar: API {}, até {} robôs ao mesmo tempo", config.apiUrl(), config.maxConcurrent());

        while (!Thread.currentThread().isInterrupted()) {
            if (slots.tryAcquire()) {
                boolean started = false;
                try {
                    var claim = api.claim();
                    if (claim.isPresent()) {
                        started = true;
                        pool.submit(() -> {
                            try {
                                runner.run(claim.get());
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
            sleep(config.pollEvery());
        }
    }

    private static void sleep(Duration d) throws InterruptedException {
        Thread.sleep(d.toMillis());
    }
}
